package com.moonsail.mqtt.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.moonsail.core.bean.Result;
import com.moonsail.core.exception.CustomException;
import com.moonsail.core.exception.ResultCodeEnum;
import com.moonsail.core.utils.AesCryptoUtil;
import com.moonsail.core.utils.StringUtils;
import com.moonsail.flow.dto.RuleChainExecuteResultDTO;
import com.moonsail.flow.entity.RuleChainEntity;
import com.moonsail.flow.service.RuleChainService;
import com.moonsail.mqtt.entity.ConfigMqttEntity;
import com.moonsail.mqtt.mapper.ConfigMqttDetailMapper;
import com.moonsail.mqtt.vo.ConfigMqttDetailVO;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.mqttv5.client.*;
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence;
import org.eclipse.paho.mqttv5.common.MqttException;
import org.eclipse.paho.mqttv5.common.MqttMessage;
import org.eclipse.paho.mqttv5.common.MqttSubscription;
import org.eclipse.paho.mqttv5.common.packet.MqttProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MQTT消费者服务类
 * 负责管理MQTT客户端连接、消息订阅和处理
 * 使用MQTT 5.0的共享订阅功能避免多个实例重复消费同一消息
 */
@Service
@Slf4j
public class MqttConsumerService {

    private final String INSTANCE_ID = UUID.randomUUID().toString().replace("-", "");

    // 存储MQTT客户端（key：configId，value：MqttClient）
    private final Map<Long, MqttClient> mqttClientMap = new ConcurrentHashMap<>();

    // 专用线程池：处理消费者初始化
    private final ExecutorService mqttInitExecutor = new ThreadPoolExecutor(
            2,
            10,
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(100),
            new ThreadFactory() {
                private final AtomicInteger threadNumber = new AtomicInteger(1);

                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "mqtt-init-" + threadNumber.getAndIncrement());
                    t.setDaemon(false);
                    return t;
                }
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    @Resource
    private ConfigMqttService configMqttService;

    @Resource
    private ConfigMqttDetailMapper configMqttDetailMapper;

    @Resource
    private TDengineDataService tdengineDataService;

    @Resource
    private AesCryptoUtil aesCryptoUtil;

    @Resource
    private RuleChainService ruleChainService;

    /**
     * 共享订阅组名前缀，从配置文件读取
     */
    @Value("${mqtt.consumer.share-group-prefix:group_}")
    private String shareGroupPrefix;

    /**
     * 应用启动后初始化所有启用的MQTT消费者
     */
    @PostConstruct
    public void initMqttConsumers() {
        log.info("开始初始化MQTT消费者");
        try {
            // 异步初始化，避免阻塞应用启动
            mqttInitExecutor.submit(() -> {
                try {
                    // 添加延迟，确保Spring完全初始化
                    Thread.sleep(5000);

                    // 查询所有启用的MQTT配置（status=1，未删除）
                    LambdaQueryWrapper<ConfigMqttEntity> queryWrapper = new LambdaQueryWrapper<>();
                    queryWrapper.eq(ConfigMqttEntity::getStatus, 1)
                            .eq(ConfigMqttEntity::getIsDeleted, 0);
                    List<ConfigMqttEntity> enableConfigs = configMqttService.list(queryWrapper);

                    // 为每个启用的配置创建MQTT客户端（异步处理）
                    for (ConfigMqttEntity config : enableConfigs) {
                        mqttInitExecutor.submit(() -> {
                            try {
                                // 添加延迟，避免同时连接多个MQTT服务器造成资源竞争
                                Thread.sleep(1000);
                                startConsumer(config);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            } catch (Exception e) {
                                log.error("MQTT消费者初始化失败（configId：{}）", config.getId(), e);
                            }
                        });
                    }
                } catch (Exception e) {
                    log.error("MQTT消费者批量初始化失败", e);
                }
            });
        } catch (Exception e) {
            log.error("MQTT消费者初始化提交失败", e);
        }
        log.info("MQTT消费者初始化任务已提交");
    }

    /**
     * 启动单个MQTT消费者
     *
     * @param configMqttEntity MQTT配置实体
     */
    public void startConsumer(ConfigMqttEntity configMqttEntity) {
        // 检查是否已存在该配置的消费者，如果存在则先停止
        if (mqttClientMap.containsKey(configMqttEntity.getId())) {
            log.info("检测到已存在的MQTT消费者实例，准备停止并重新创建，configId: {}", configMqttEntity.getId());
            stopConsumer(configMqttEntity.getId());
        }

        try {
            // 1. 直接使用密码（前端传过来的已经是加密的）
            String password = configMqttEntity.getPassword();
            String decryptPwd = aesCryptoUtil.decrypt(password);

            // 2. 添加调试日志
            log.debug("准备连接MQTT服务器 - configId: {}, serverUri: {}, username: {}, passwordLength: {}",
                    configMqttEntity.getId(), configMqttEntity.getServerUri(), configMqttEntity.getUsername(),
                    password != null ? password.length() : 0);

            // 3. 创建MQTT客户端
            String clientId = "mqtt_consumer_" + configMqttEntity.getId() + "_" + INSTANCE_ID;
            MqttClient client = new MqttClient(configMqttEntity.getServerUri(), clientId, new MemoryPersistence());

            // 4. 配置连接参数
            MqttConnectionOptions connectOptions = new MqttConnectionOptions();
            connectOptions.setUserName(configMqttEntity.getUsername());
            // 传入解密后的明文密码字节数组
            connectOptions.setPassword(decryptPwd.getBytes());

            // 开启自动重连
            connectOptions.setAutomaticReconnect(true);
            connectOptions.setConnectionTimeout(15); // 连接超时（秒）
            connectOptions.setKeepAliveInterval(30); // 心跳间隔（秒）
            connectOptions.setCleanStart(false);

            connectOptions.setSessionExpiryInterval(4294967295L);

            // 5. 设置消息回调
            client.setCallback(new MqttCallback() {
                @Override
                public void disconnected(MqttDisconnectResponse disconnectResponse) {
                    log.warn("MQTT连接断开（configId：{}，reason：{}）", configMqttEntity.getId(), disconnectResponse.getReasonString());
                }

                @Override
                public void mqttErrorOccurred(MqttException exception) {
                    log.error("MQTT发生错误（configId：{}）", configMqttEntity.getId(), exception);
                }

                @Override
                public void messageArrived(String topic, MqttMessage message) {
                    log.debug("收到MQTT消息（configId：{}，topic：{}，messageId：{}）", configMqttEntity.getId(), topic, message.getId());
                    // 处理消费消息并存储到TDengine
                    saveConsumeData(configMqttEntity, topic, message);
                    // 消费后，执行指定规则链（触发执行规则引擎）
                    executeRuleChain(configMqttEntity, topic, message);
                }

                @Override
                public void deliveryComplete(IMqttToken token) {
                    // 消费端无需处理
                }

                @Override
                public void connectComplete(boolean reconnect, String serverURI) {
                    if (reconnect) {
                        log.info("MQTT重新连接成功（configId：{}，serverURI：{}）", configMqttEntity.getId(), serverURI);
                        subscribeToTopic(client, configMqttEntity);
                    } else {
                        log.info("MQTT首次连接成功（configId：{}，serverURI：{}）", configMqttEntity.getId(), serverURI);
                    }
                }

                @Override
                public void authPacketArrived(int reasonCode, MqttProperties properties) {
                    log.debug("收到认证包（configId：{}，reasonCode：{}）", configMqttEntity.getId(), reasonCode);
                }
            });

            // 6. 连接服务器
            client.connect(connectOptions);

            // 7. 订阅Topic
            subscribeToTopic(client, configMqttEntity);

            mqttClientMap.put(configMqttEntity.getId(), client);
            log.info("MQTT消费者启动成功（configId：{}，topic：{}，clientId：{}），当前总消费者数: {}",
                    configMqttEntity.getId(), configMqttEntity.getTopic(), clientId, mqttClientMap.size());

        } catch (Exception e) {
            log.error("MQTT消费者启动失败（configId：{}，serverUri：{}，username：{}）",
                    configMqttEntity.getId(), configMqttEntity.getServerUri(), configMqttEntity.getUsername(), e);

            // 处理“启动即失败”的情况：异步延迟重试
            mqttInitExecutor.submit(() -> {
                try {
                    log.info("将在 10 秒后尝试重新初始化消费者（configId：{}）", configMqttEntity.getId());
                    Thread.sleep(10000);
                    // 递归调用重试
                    startConsumer(configMqttEntity);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (Exception retryEx) {
                    log.error("重试启动消费者异常（configId：{}）", configMqttEntity.getId(), retryEx);
                }
            });
        }
    }

    /**
     * 执行订阅
     * 包含在首次连接和重连成功回调中调用
     */
    private void subscribeToTopic(MqttClient client, ConfigMqttEntity config) {
        try {
            if (client == null || !client.isConnected()) {
                return;
            }

            // 使用MQTT 5.0共享订阅格式订阅主题
            String sharedTopic = "$share/" + shareGroupPrefix + config.getId() + "/" + config.getTopic();
            MqttSubscription subscription = new MqttSubscription(sharedTopic, 1);

            client.subscribe(new MqttSubscription[]{subscription});

            log.info("MQTT订阅成功（configId：{}，topic：{}）", config.getId(), sharedTopic);
        } catch (MqttException e) {
            log.error("MQTT订阅失败（configId：{}）", config.getId(), e);
        }
    }

    /**
     * 停止单个MQTT消费者
     */
    public void stopConsumer(Long configId) {
        MqttClient client = mqttClientMap.get(configId);
        if (client != null) {
            try {
                if (client.isConnected()) {
                    client.disconnect();
                }
                client.close();
                mqttClientMap.remove(configId);

                log.info("MQTT消费者停止成功（configId：{}）", configId);
            } catch (MqttException e) {
                log.error("MQTT消费者停止失败（configId：{}）", configId, e);
                mqttClientMap.remove(configId);
            }
        }
    }

    /**
     * 处理消费消息并存储到TDengine
     * 通过MQTT 5.0共享订阅避免多实例重复消费
     */
    public void saveConsumeData(ConfigMqttEntity configMqttEntity, String topic, MqttMessage message) {
        try {
            // 直接解析消息并存储，不进行重复检查，直接消费
            parseAndSaveToTDengine(configMqttEntity, topic, message);
            log.debug("MQTT消息处理成功（configId：{}，topic：{}）", configMqttEntity.getId(), topic);
        } catch (Exception e) {
            log.error("MQTT消息处理失败（configId：{}，topic：{}）", configMqttEntity.getId(), topic, e);
        }
    }

    /**
     * 解析MQTT消息并存储到TDengine
     */
    private void parseAndSaveToTDengine(ConfigMqttEntity configMqttEntity, String topic, MqttMessage message) {
        try {
            // 1. 查询当前配置的字段定义
            List<ConfigMqttDetailVO> configMqttDetailVOS = configMqttDetailMapper.selectVoByConfigId(configMqttEntity.getId());
            if (configMqttDetailVOS.isEmpty()) {
                log.debug("MQTT配置无字段定义（configId：{}），跳过消息存储", configMqttEntity.getId());
                return;
            }

            // 2. 解析MQTT消息 payload（JSON格式）
            String payload = new String(message.getPayload());
            JSONObject jsonPayload;
            try {
                jsonPayload = JSON.parseObject(payload);
            } catch (Exception e) {
                log.warn("MQTT消息非有效JSON（configId：{}），payload：{}", configMqttEntity.getId(), payload);
                return;
            }

            // 3. 调用TDengine服务存储数据
            tdengineDataService.saveDataToTDengine(configMqttEntity.getId(), topic, jsonPayload, configMqttDetailVOS);

        } catch (Exception e) {
            log.error("MQTT消息解析并存储到TDengine失败（configId：{}）", configMqttEntity.getId(), e);
            throw new CustomException(ResultCodeEnum.UNKNOWN.getCode(), "MQTT消息解析并存储到TDengine失败", e);
        }
    }

    /**
     * 执行规则链（需要先配置）
     *
     * @param configMqttEntity MQTT配置实体
     * @param topic            MQTT主题
     * @param message          MQTT消息
     */
    private void executeRuleChain(ConfigMqttEntity configMqttEntity, String topic, MqttMessage message) {
        try {
            // 检查是否配置了规则链编码
            if (configMqttEntity.getRuleChainId() != null) {
                log.debug("准备执行规则链，configId：{}，ruleChainId：{}", configMqttEntity.getId(), configMqttEntity.getRuleChainId());

                // 解析MQTT消息 payload（JSON格式）
                String payload = new String(message.getPayload());
                JSONObject jsonPayload;
                try {
                    jsonPayload = JSON.parseObject(payload);
                } catch (Exception e) {
                    log.warn("MQTT消息非有效JSON，无法传递给规则链（configId：{}），payload：{}", configMqttEntity.getId(), payload);
                    return;
                }

                // 查询当前配置的字段定义，用于参数key标准化
                List<ConfigMqttDetailVO> configMqttDetailVOS = configMqttDetailMapper.selectVoByConfigId(configMqttEntity.getId());

                // 创建标准化key的payload副本
                JSONObject normalizedPayload = new JSONObject();
                if (jsonPayload != null) {
                    // 建立paramKey到normalizeKey的映射关系
                    Map<String, String> keyMapping = new HashMap<>();
                    for (ConfigMqttDetailVO detail : configMqttDetailVOS) {
                        String paramKey = detail.getParamKey();
                        String normalizeKey = StringUtils.isNotEmpty(detail.getNormalizeKey()) ? detail.getNormalizeKey() : paramKey;
                        keyMapping.put(paramKey, normalizeKey);
                    }

                    // 转换payload中的key为标准化key
                    for (Map.Entry<String, Object> entry : jsonPayload.entrySet()) {
                        String originalKey = entry.getKey();
                        Object value = entry.getValue();
                        // 如果有映射关系，使用标准化key，否则保留原始key
                        String normalizedKey = keyMapping.getOrDefault(originalKey, originalKey);
                        normalizedPayload.put(normalizedKey, value);
                    }
                }

                // 执行规则链
                Map<String, Object> params = new HashMap<>();
                params.put("mqttConfigId", configMqttEntity.getId());
                params.put("topic", topic);
                // 传递标准化key的payload
                params.put("payload", normalizedPayload);

                Long ruleChainId = configMqttEntity.getRuleChainId();

                RuleChainEntity ruleChainEntity = ruleChainService.getRuleChainById(ruleChainId);
                if (ruleChainEntity == null) {
                    log.warn("规则链不存在，无法执行（configId：{}，ruleChainId：{}）", configMqttEntity.getId(), ruleChainId);
                    return;
                }
                String chainCode = ruleChainEntity.getChainCode();

                Result<RuleChainExecuteResultDTO> result = ruleChainService.executeRuleChain(chainCode, params);

                if (!result.getSuccess()) {
                    log.warn("规则链执行失败（configId：{}，ruleChainId：{}），原因：{}", configMqttEntity.getId(), configMqttEntity.getRuleChainId(), result.getMsg());
                } else {
                    log.debug("规则链执行成功（configId：{}，ruleChainId：{}）", configMqttEntity.getId(), configMqttEntity.getRuleChainId());
                }
            } else {
                log.debug("未配置规则链ID，跳过规则链执行（configId：{}）", configMqttEntity.getId());
            }
        } catch (Exception e) {
            log.error("执行规则链时发生错误（configId：{}，ruleChainId：{}）", configMqttEntity.getId(), configMqttEntity.getRuleChainId(), e);
        }
    }

    /**
     * 重启消费者（配置变更时调用）
     */
    public void restartConsumer(ConfigMqttEntity configMqttEntity) {
        log.info("准备重启MQTT消费者（configId：{}）", configMqttEntity.getId());
        // 先停止旧消费者
        stopConsumer(configMqttEntity.getId());
        // 再启动新消费者（仅启用状态）
        if (configMqttEntity.getStatus() == 1 && configMqttEntity.getIsDeleted() == 0) {
            startConsumer(configMqttEntity);
        }
    }

    @Scheduled(fixedRate = 30000)
    public void monitorMqttConnection() {
        if (mqttClientMap.isEmpty()) {
            return;
        }
        log.debug("监控MQTT连接状态，共{}个客户端", mqttClientMap.size());
        for (Map.Entry<Long, MqttClient> entry : mqttClientMap.entrySet()) {
            Long configId = entry.getKey();
            MqttClient client = entry.getValue();
            try {
                if (!client.isConnected()) {
                    log.warn("监控报警：MQTT连接已断开（configId：{}），正在等待 Paho 自动重连...", configId);
                }
            } catch (Exception e) {
                log.error("监控MQTT连接失败（configId：{}）", configId, e);
            }
        }
    }

    /**
     * 销毁时关闭线程池
     */
    @PreDestroy
    public void destroyExecutor() {
        log.info("关闭MQTT初始化线程池");
        mqttInitExecutor.shutdown();
        try {
            if (!mqttInitExecutor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) {
                mqttInitExecutor.shutdownNow();
                log.warn("MQTT线程池强制关闭");
            }
        } catch (InterruptedException e) {
            mqttInitExecutor.shutdownNow();
        }
    }
}
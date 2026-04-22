package com.ragai.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * 应用配置类
 * 
 * 读取应用级别的配置，如mock模式开关
 */
@Data
@Configuration
public class AppConfig {

    /**
     * 是否启用mock模式
     * 当没有实际LLM服务时，启用mock模式进行流程测试
     */
    @Value("${app.mock.enabled:false}")
    private boolean mockEnabled;
}

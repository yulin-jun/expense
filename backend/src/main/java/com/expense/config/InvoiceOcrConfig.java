package com.expense.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 发票异步识别线程池：发票上传时只落库（待识别），报销单保存成功后由后台线程调用 OCR，
 * 避免识别耗时阻塞报销单保存。
 */
@Configuration
public class InvoiceOcrConfig {

    @Bean(name = "invoiceOcrExecutor")
    public ThreadPoolTaskExecutor invoiceOcrExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("invoice-ocr-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}

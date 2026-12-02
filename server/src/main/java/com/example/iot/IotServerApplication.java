package com.example.iot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 应用入口。Spring Boot 启动类，扫描 com.example.iot 下的组件。
 */
@SpringBootApplication
@EnableScheduling
public class IotServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(IotServerApplication.class, args);
	}

}

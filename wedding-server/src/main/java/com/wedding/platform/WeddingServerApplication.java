package com.wedding.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 应用启动类。 */
@SpringBootApplication
public class WeddingServerApplication {

	/**
	 * 应用入口，启动 Spring Boot 应用。
	 *
	 * @param args 字符串
	 */
	public static void main(String[] args) {
		SpringApplication.run(WeddingServerApplication.class, args);
	}

}

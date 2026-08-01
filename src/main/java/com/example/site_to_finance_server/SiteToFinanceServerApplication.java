package com.example.site_to_finance_server;

import com.example.site_to_finance_server.finance.config.FinanceAssumptions;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(FinanceAssumptions.class)
public class SiteToFinanceServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(SiteToFinanceServerApplication.class, args);
	}

}

package com.example.taxinvoice;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan("com.example.taxinvoice.repository")
public class TaxInvoiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(TaxInvoiceApplication.class, args);
	}
}

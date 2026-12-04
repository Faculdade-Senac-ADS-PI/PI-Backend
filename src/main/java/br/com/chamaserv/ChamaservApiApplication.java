package br.com.chamaserv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ChamaservApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChamaservApiApplication.class, args);
    }
}

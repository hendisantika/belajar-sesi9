package id.autochem.hacktiv8.configserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

// pom.xml config-server:
//   org.springframework.cloud:spring-cloud-config-server

@SpringBootApplication
@EnableConfigServer                          // REST API: /{application}/{profile}
public class ConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}

package id.autochem.hacktiv8.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

// pom.xml eureka-server:
//   org.springframework.cloud:spring-cloud-starter-netflix-eureka-server

@SpringBootApplication
@EnableEurekaServer                          // aktifkan registry + dashboard
public class EurekaServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}

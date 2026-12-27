package site.govana.vyzedesk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import site.govana.vyzedesk.config.VyzeProperties;

@SpringBootApplication
@EnableConfigurationProperties(VyzeProperties.class)
public class VyzeDeskApplication {

    public static void main(String[] args) {
        SpringApplication.run(VyzeDeskApplication.class, args);
    }
}

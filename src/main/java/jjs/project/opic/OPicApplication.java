package jjs.project.opic;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@EnableJpaAuditing
@SpringBootApplication
public class OPicApplication {

    public static void main(String[] args) {
        SpringApplication.run(OPicApplication.class, args);
    }

}

package dev.nothingthrew;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

// Fully qualified bean names, so that two cases can both have an "OrderService".
@SpringBootApplication(nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class NothingThrewApplication {

    public static void main(String[] args) {
        SpringApplication.run(NothingThrewApplication.class, args);
    }
}

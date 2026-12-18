package com.stowa.FlareAPI;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
        properties = {
            "flare.admin.email=" + ApiTest.ADMIN_EMAIL,
            "flare.admin.password=" + ApiTest.ADMIN_PASSWORD
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public @interface ApiTest {
    String ADMIN_EMAIL = "admin@flare.test";
    String ADMIN_PASSWORD = "admin-password";
}

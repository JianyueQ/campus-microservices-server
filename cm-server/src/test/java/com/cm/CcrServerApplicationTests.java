package com.cm;

import com.cm.config.WebSocketConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.util.DigestUtils;

@SpringBootTest
class CcrServerApplicationTests {

    @Test
    void contextLoads() {
    }

    @Test
    void testPassword() {
    	String password = "qusehng";
    	//加密密码
        String encodedPassword = DigestUtils.md5DigestAsHex(password.getBytes());
        System.out.println(encodedPassword);
    }

}

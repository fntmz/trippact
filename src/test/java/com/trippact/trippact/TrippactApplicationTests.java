package com.trippact.trippact;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class TrippactApplicationTests extends DatabaseTestSupport {

	@Test
	void contextLoads() {
	}

}

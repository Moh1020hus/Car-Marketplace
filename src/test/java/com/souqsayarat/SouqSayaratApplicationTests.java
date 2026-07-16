package com.souqsayarat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "storage.s3.auto-create-bucket=false")
class SouqSayaratApplicationTests {

	/**
	 * Verifies that the complete Spring application context starts with test-safe storage bootstrap settings.
	 */
	@Test
	void contextLoads() {
	}

}

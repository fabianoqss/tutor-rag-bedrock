package com.fabiano.rag;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.ai.vectorstore.bedrock-knowledge-base.knowledge-base-id=test-kb")
class RagApplicationTests {

	@Test
	void contextLoads() {
	}

}

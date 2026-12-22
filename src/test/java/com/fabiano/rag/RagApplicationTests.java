package com.fabiano.rag;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "BEDROCK_KNOWLEDGE_BASE_ID=test-kb",
        "BEDROCK_DATA_SOURCE_ID=test-source",
        "TUTOR_DOCUMENTOS_BUCKET=test-bucket"
})
class RagApplicationTests {

	@Test
	void contextLoads() {
	}

}

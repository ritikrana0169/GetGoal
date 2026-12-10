package com.getgoal;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.data.mongodb.uri=mongodb://localhost:27017/interviewprime")
class GetGoalBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}

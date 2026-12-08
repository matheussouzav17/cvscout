package pt.cvscout;

import org.springframework.boot.SpringApplication;

public class TestCvscoutApplication {

	public static void main(String[] args) {
		SpringApplication.from(CvscoutApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}

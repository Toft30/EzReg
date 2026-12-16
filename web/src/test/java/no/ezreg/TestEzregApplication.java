package no.ezreg;

import org.springframework.boot.SpringApplication;

public class TestEzregApplication {

	public static void main(String[] args) {
		SpringApplication.from(EzregApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}

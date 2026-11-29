package com.denos.shiftsync;

import org.springframework.boot.SpringApplication;

public class TestShiftsyncApplication {

	public static void main(String[] args) {
		SpringApplication.from(ShiftsyncApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}

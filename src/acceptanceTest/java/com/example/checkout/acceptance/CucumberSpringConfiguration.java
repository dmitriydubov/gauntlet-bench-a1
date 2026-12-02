package com.example.checkout.acceptance;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * One Spring context for all scenarios (cucumber-spring), the real application on a random port. The stand replaces
 * the clock with one the scenarios set and gives every scenario empty stores, so that scenarios stay independent.
 * Step definitions live in this package (acceptance.glue in gauntlet/config/gauntlet.properties).
 */
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(AcceptanceStand.class)
public class CucumberSpringConfiguration {
}

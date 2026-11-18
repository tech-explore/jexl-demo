package org.xplore.bluesky.poc.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import org.junit.jupiter.api.Test;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;

class LoggingFoundationTest {
    @Test
    void log4j2IsTheActiveSlf4jProvider() {
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        assertEquals("org.apache.logging.slf4j.Log4jLoggerFactory", factory.getClass().getName());
    }

    @Test
    void log4j2ConfigurationIsOnTheRuntimeClasspath() {
        URL configuration = getClass().getClassLoader().getResource("log4j2.xml");
        assertNotNull(configuration);
        assertTrue(configuration.toString().endsWith("log4j2.xml"));
    }
}

package com.nchl.javaparser;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;

@SpringBootApplication
public class JavaParserApplication {
    public static void main(String[] args) {
        verifyEnvironment();
        SpringApplication.run(JavaParserApplication.class, args);
    }

    private static void verifyEnvironment() {
        try {
            // Verify javac is available
            Process process = new ProcessBuilder("javac", "-version").start();
            if (process.waitFor() != 0) {
                throw new IllegalStateException("javac not found in PATH");
            }

            // Verify Java version
            String version = System.getProperty("java.version");
            if (!version.startsWith("17")) {
                throw new IllegalStateException("JDK 17 required, found: " + version);
            }

            System.out.println("Environment verification passed");
        } catch (Exception e) {
            throw new RuntimeException("Environment verification failed", e);
        }
    }
}
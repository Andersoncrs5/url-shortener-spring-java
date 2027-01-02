package com.read.api;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;
import org.springframework.test.context.DynamicPropertyRegistrar;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {
//
//	@Bean
//	@ServiceConnection
//	LgtmStackContainer grafanaLgtmContainer() {
//		return new LgtmStackContainer(DockerImageName.parse("grafana/otel-lgtm:latest"));
//	}

	@Bean
	@ServiceConnection
	KafkaContainer kafkaContainer() {
		return new KafkaContainer(DockerImageName.parse("apache/kafka-native:latest"));
	}

	@Bean
	@ServiceConnection
	MongoDBContainer mongoDbContainer() {
		return new MongoDBContainer(DockerImageName.parse("mongo:latest")).withReplicaSet();
	}

	@Bean
	DynamicPropertyRegistrar mongoContainerProperties(MongoDBContainer mongo) {
		return registry -> registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
	}

	@Bean
	DynamicPropertyRegistrar kafkaContainerProperties(KafkaContainer kafka) {
		return registry -> registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
	}

	@Bean
	@ServiceConnection(name = "redis")
	GenericContainer<?> redisContainer() {
		return new GenericContainer<>(DockerImageName.parse("redis:latest")).withExposedPorts(6379);
	}

}

package com.backend.cv.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableConfigurationProperties(CvProperties.class)
@EnableScheduling // nécessaire au job de relance des CV en attente (CvParsingRetryJob)
public class CvConfig {}

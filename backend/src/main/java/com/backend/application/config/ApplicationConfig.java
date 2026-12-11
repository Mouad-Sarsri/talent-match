package com.backend.application.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableAsync // CvScoreRefreshListener : le recalcul ne doit pas retarder la réponse de PUT /api/cv/me
class ApplicationConfig {}

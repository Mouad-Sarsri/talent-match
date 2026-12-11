package com.backend.offer.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active les tâches planifiées (idempotent si CvConfig l'a déjà fait). */
@Configuration
@EnableScheduling
class OfferConfig {}

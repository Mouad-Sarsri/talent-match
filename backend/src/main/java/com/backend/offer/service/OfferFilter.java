package com.backend.offer.service;

import com.backend.offer.entity.ContractType;

/** Tous les champs sont facultatifs. */
public record OfferFilter(String location, ContractType contractType, String keyword) {}

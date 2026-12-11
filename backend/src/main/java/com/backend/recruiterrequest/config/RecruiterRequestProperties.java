package com.backend.recruiterrequest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param autoApproveCorporateDomains approuve sans administrateur toute demande dont l'e-mail (vérifié) n'est pas
 *        d'un fournisseur grand public. DÉSACTIVÉ par défaut : n'importe qui peut vérifier une adresse sur un domaine
 *        qu'il possède, ce n'est donc pas une preuve d'appartenir à l'entreprise déclarée.
 */
@ConfigurationProperties(prefix = "recruiter-request")
public record RecruiterRequestProperties(@DefaultValue("false") boolean autoApproveCorporateDomains) {}

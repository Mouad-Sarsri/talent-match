package com.backend.ml;

import java.net.http.HttpClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(MlProperties.class)
class MlConfig {

    @Bean
    RestClient mlRestClient(MlProperties props) {
        // Builder créé ici et non injecté : Spring Boot 4 n'expose plus RestClient.Builder sans le
        // starter dédié, et ce client a de toute façon sa propre configuration (timeouts, HTTP/1.1).
        // HTTP/1.1 forcé : le client JDK tente sinon une montée h2c que certains
        // serveurs ASGI gèrent mal sur les requêtes POST avec corps.
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(props.connectTimeout())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.readTimeout());

        return RestClient.builder().baseUrl(props.baseUrl()).requestFactory(factory).build();
    }
}

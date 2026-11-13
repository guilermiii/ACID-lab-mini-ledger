package com.miniledger.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI miniLedgerOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Mini Ledger & Carteira Digital API")
                        .description("Motor transacional financeiro resiliente focado em consistência estrita de dados, " +
                                "partidas dobradas (Double-Entry Bookkeeping), prevenção absoluta de double spending " +
                                "e controle de idempotência.")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Core Banking Engineering Team")
                                .email("engineering@miniledger.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}

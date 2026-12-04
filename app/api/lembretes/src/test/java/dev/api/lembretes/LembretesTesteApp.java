package dev.api.lembretes;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;

/**
 * Configuracao minima para os testes JPA do modulo (@DataJpaTest): registra o pacote dev.api.lembretes para achar
 * entidades e repositorios do Spring Data. Nao faz component scan (os servicos sao montados no proprio teste).
 */
@SpringBootConfiguration
@AutoConfigurationPackage
public class LembretesTesteApp {
}

package dev.api.tarefas;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;

/**
 * Configuracao minima para os testes JPA do modulo (@DataJpaTest): registra o pacote dev.api.tarefas para achar
 * entidades e repositorios do Spring Data. Nao faz component scan (os servicos sao montados no proprio teste).
 */
@SpringBootConfiguration
@AutoConfigurationPackage
public class TarefasTesteApp {
}

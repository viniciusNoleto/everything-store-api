# Guia de anotações do projeto

Este documento lista **todas as anotações usadas no código** do Everything Store API (Spring Boot 4.2, Java 25),
agrupadas pela biblioteca de origem. Para cada uma: o que faz, onde pode ser colocada (o *target*), onde ela
aparece neste projeto e quais parâmetros e variações existem.

> **Caminhos:** para encurtar, `api/` significa `src/main/java/noleto/vinicius/a/everything/store/api/`
> e `test/` significa `src/test/java/noleto/vinicius/a/everything/store/api/`.

## Sumário

1. [Conceitos rápidos](#1-conceitos-rápidos)
2. [Java (meta-anotações e `@Override`)](#2-java-meta-anotações-e-override)
3. [Spring Boot](#3-spring-boot)
4. [Spring Core / Context (beans e configuração)](#4-spring-core--context-beans-e-configuração)
5. [Spring Web MVC (controllers e HTTP)](#5-spring-web-mvc-controllers-e-http)
6. [Spring Transaction](#6-spring-transaction)
7. [Spring Data JPA (repositórios)](#7-spring-data-jpa-repositórios)
8. [Jakarta Persistence / JPA (mapeamento de entidades)](#8-jakarta-persistence--jpa-mapeamento-de-entidades)
9. [Hibernate (extensões do JPA)](#9-hibernate-extensões-do-jpa)
10. [Jakarta Bean Validation](#10-jakarta-bean-validation)
11. [Lombok](#11-lombok)
12. [Anotações próprias do projeto](#12-anotações-próprias-do-projeto)
13. [Testes (JUnit 5 e Spring Boot Test)](#13-testes-junit-5-e-spring-boot-test)
14. [Tabela-resumo](#14-tabela-resumo)

---

## 1. Conceitos rápidos

- **Anotação** é um metadado (`@Nome`) colocado sobre classes, métodos, campos, parâmetros etc. Sozinha ela não
  faz nada: alguém precisa **ler** a anotação e agir. Quem lê pode ser:
  - o **compilador** (`@Override`);
  - um **processador de anotações** em tempo de compilação, que gera código (Lombok);
  - um **framework em tempo de execução**, via reflexão (Spring, Hibernate, Bean Validation, JUnit).
- **Target** (`@Target`) diz onde a anotação pode ser colocada; **Retention** (`@Retention`) diz até quando ela
  existe (só no código-fonte, no `.class` ou em tempo de execução).
- **Proxy:** várias anotações do Spring (`@Transactional`, `@Scheduled`...) funcionam porque o Spring envolve o bean
  em um proxy. Consequência importante: **chamar um método anotado de dentro da própria classe (`this.metodo()`)
  ignora a anotação**, porque a chamada não passa pelo proxy.
- **Estereótipo:** `@Component` e suas "especializações" (`@Configuration`, `@RestController`,
  `@RestControllerAdvice`, `@Service`, `@Repository`) marcam uma classe para virar um bean gerenciado pelo Spring.

---

## 2. Java (meta-anotações e `@Override`)

### `@Override` — `java.lang`

- **O que faz:** avisa ao compilador que o método sobrescreve um método da superclasse ou implementa um de uma
  interface. Se não houver método correspondente (erro de digitação, assinatura diferente), a compilação falha.
- **Onde pode ser usada:** métodos.
- **Parâmetros:** nenhum. Retenção `SOURCE` (some depois de compilar).
- **No projeto:** `api/common/security/AuthInterceptor.java` (`preHandle`),
  `api/common/security/CurrentUserArgumentResolver.java` (`supportsParameter`, `resolveArgument`),
  `api/common/config/WebConfig.java` (`addInterceptors`, `addArgumentResolvers`),
  `api/modules/user/AdminUserSeeder.java` (`run`).

**Exemplo — o erro que ela evita:**

```java
public class AuthInterceptor implements HandlerInterceptor {

    @Override   // ok: existe preHandle(...) em HandlerInterceptor
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) { ... }

    @Override   // ERRO de compilação: "method does not override or implement a method from a supertype"
    public boolean prehandle(HttpServletRequest request, HttpServletResponse response, Object handler) { ... }
    // Sem o @Override, o "prehandle" com h minúsculo compilaria como um método novo, que o Spring nunca chamaria
    // — e nenhum endpoint estaria protegido.
}
```

### `@Target` — `java.lang.annotation`

- **O que faz:** meta-anotação (anotação de anotação). Define em quais elementos a anotação criada pode ser
  aplicada. Usar fora disso é erro de compilação.
- **Onde pode ser usada:** apenas na declaração de outra anotação (`@interface`).
- **Parâmetro:** `value` — um ou mais `ElementType`:
  | `ElementType` | Onde |
  |---|---|
  | `TYPE` | classe, interface, enum, record, anotação |
  | `METHOD` | método |
  | `FIELD` | campo (inclui constantes de enum) |
  | `PARAMETER` | parâmetro de método/construtor |
  | `CONSTRUCTOR` | construtor |
  | `LOCAL_VARIABLE` | variável local |
  | `ANNOTATION_TYPE` | outra anotação (para criar meta-anotações) |
  | `PACKAGE` | `package-info.java` |
  | `TYPE_PARAMETER` | parâmetro de tipo genérico (`<@Anot T>`) |
  | `TYPE_USE` | qualquer uso de tipo (`List<@NotBlank String>`) |
  | `MODULE` | `module-info.java` |
  | `RECORD_COMPONENT` | componente de record |
- Sem `@Target`, a anotação vale para quase todo lugar de declaração.
- **No projeto:**
  - `@Target({ElementType.METHOD, ElementType.TYPE})` em `api/common/security/Authenticated.java` e
    `api/common/security/AdminOnly.java` (podem ir no método ou na classe do controller);
  - `@Target(ElementType.PARAMETER)` em `api/common/security/CurrentUser.java` (só em parâmetros).

**Exemplos de variações:**

```java
// Um alvo só: o do projeto
@Target(ElementType.PARAMETER)
public @interface CurrentUser {}

public UserResponse me(@CurrentUser AuthUser user) { ... }   // ok
@CurrentUser public UserResponse me() { ... }                // ERRO: não pode ir em método

// Vários alvos: método OU classe
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface AdminOnly {}

@AdminOnly public class ReportController { ... }             // ok (TYPE)
@AdminOnly public void destroy(...) { ... }                  // ok (METHOD)

// Campos e componentes de record
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT})
public @interface Sensitive {}

public record LoginRequest(String email, @Sensitive String password) {}   // ok

// TYPE_USE: anota o *uso* de um tipo, inclusive dentro de genéricos
@Target(ElementType.TYPE_USE)
public @interface Trimmed {}

List<@Trimmed String> options;   // só compila por causa do TYPE_USE
// É assim que o Bean Validation permite List<@NotBlank String> (ver seção 10).
```

### `@Retention` — `java.lang.annotation`

- **O que faz:** meta-anotação que define até quando a anotação é mantida.
- **Onde pode ser usada:** apenas na declaração de outra anotação.
- **Parâmetro:** `value` — um `RetentionPolicy`:
  - `SOURCE`: descartada pelo compilador (ex.: `@Override`, anotações do Lombok);
  - `CLASS` (padrão): fica no `.class` mas não é visível por reflexão;
  - `RUNTIME`: visível por reflexão em tempo de execução. **Obrigatório** quando um framework precisa ler a anotação
    enquanto a aplicação roda.
- **No projeto:** `@Retention(RetentionPolicy.RUNTIME)` em `Authenticated`, `AdminOnly` e `CurrentUser` — o
  `AuthInterceptor` e o `CurrentUserArgumentResolver` as procuram por reflexão em cada requisição.

**Exemplo — o que muda com cada valor:**

```java
@Retention(RetentionPolicy.SOURCE)    // some ao compilar: só o compilador/processador vê (@Override, Lombok)
@Retention(RetentionPolicy.CLASS)     // vai para o .class, mas a reflexão não enxerga (ferramentas de bytecode)
@Retention(RetentionPolicy.RUNTIME)   // a reflexão enxerga: é o que o Spring precisa

// O que o AuthInterceptor faz, simplificado:
boolean adminOnly = handlerMethod.hasMethodAnnotation(AdminOnly.class);
// Com RUNTIME → true quando o método tem @AdminOnly.
// Se alguém trocar para CLASS (ou apagar o @Retention, já que CLASS é o padrão) → sempre false,
// sem nenhum erro: o código compila, sobe, e os endpoints de admin ficam abertos.
```

---

## 3. Spring Boot

### `@SpringBootApplication` — `org.springframework.boot.autoconfigure`

- **O que faz:** marca a classe principal. É um atalho que combina três anotações:
  - `@SpringBootConfiguration` (uma `@Configuration`);
  - `@EnableAutoConfiguration` (liga a autoconfiguração: DataSource, JPA, Jackson, MVC... a partir do classpath e do
    `application.yml`);
  - `@ComponentScan` (procura beans no pacote da classe e em todos os subpacotes — por isso `Application` fica no
    pacote raiz `...everything.store.api`).
- **Onde pode ser usada:** classe (normalmente uma só por aplicação, com o `main`).
- **Parâmetros principais:**
  - `exclude` / `excludeName`: desliga autoconfigurações específicas (ex.: `exclude = DataSourceAutoConfiguration.class`);
  - `scanBasePackages` / `scanBasePackageClasses`: muda os pacotes varridos;
  - `proxyBeanMethods` (padrão `true`): se métodos `@Bean` são interceptados para devolver sempre o mesmo singleton.
- **No projeto:** `api/Application.java`.

**Exemplos de variações:**

```java
// O do projeto: tudo padrão
@SpringBootApplication
public class Application { ... }

// Desligar uma autoconfiguração (ex.: um serviço que não usa banco, mas tem o driver no classpath)
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
// mesmo efeito pelo application.yml:
//   spring.autoconfigure.exclude: <nome completo da classe de autoconfiguração>

// Varrer também um pacote que NÃO está abaixo do pacote da classe principal
@SpringBootApplication(scanBasePackages = {
    "noleto.vinicius.a.everything.store.api",
    "com.empresa.shared"          // sem isso, beans daqui seriam ignorados
})

// O que ela é "por extenso":
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan
public class Application { ... }
```


### `@ConfigurationPropertiesScan` — `org.springframework.boot.context.properties`

- **O que faz:** procura classes/records anotados com `@ConfigurationProperties` e os registra como beans
  automaticamente (sem precisar de `@Component` nem de `@EnableConfigurationProperties(...)`).
- **Onde pode ser usada:** classe de configuração (normalmente a principal).
- **Parâmetros:** `value`/`basePackages` e `basePackageClasses` para restringir os pacotes. Sem parâmetros, varre a
  partir do pacote da classe anotada.
- **No projeto:** `api/Application.java`. É ela que faz `AuthProperties` e `AdminSeedProperties` virarem beans.

**Exemplos de variações:**

```java
@ConfigurationPropertiesScan                                          // o do projeto: varre tudo abaixo de Application
@ConfigurationPropertiesScan("noleto.vinicius.a.everything.store.api.modules.auth")   // só esse pacote

// Alternativa sem scan: listar as classes uma a uma
@EnableConfigurationProperties({AuthProperties.class, AdminUserSeeder.AdminSeedProperties.class})
```

### `@ConfigurationProperties` — `org.springframework.boot.context.properties`

- **O que faz:** liga (*bind*) um grupo de propriedades do `application.yml`/variáveis de ambiente a um objeto
  tipado. Com record, o binding é feito pelo construtor e o objeto fica imutável. O nome é tolerante
  (*relaxed binding*): `access-token-ttl-minutes`, `accessTokenTtlMinutes` e `APP_AUTH_ACCESS_TOKEN_TTL_MINUTES`
  caem no mesmo componente `accessTokenTtlMinutes`.
- **Onde pode ser usada:** classe/record (registrada por `@ConfigurationPropertiesScan`,
  `@EnableConfigurationProperties` ou `@Component`) ou método `@Bean`.
- **Parâmetros:**
  - `value`/`prefix`: o prefixo das propriedades (ex.: `"app.auth"`);
  - `ignoreInvalidFields` (padrão `false`): ignora valores que não convertem para o tipo;
  - `ignoreUnknownFields` (padrão `true`): ignora propriedades do prefixo que não têm campo correspondente.
- **Variações relacionadas:** `@DefaultValue` (em componente de record, valor padrão), `@Validated` na classe para
  validar com Bean Validation, `@NestedConfigurationProperty`, `@DurationUnit`/`@DataSizeUnit`.
- **No projeto:**
  - `api/modules/auth/AuthProperties.java` — `@ConfigurationProperties("app.auth")` em
    `record AuthProperties(int accessTokenTtlMinutes, int refreshTokenTtlDays)`;
  - `api/modules/user/AdminUserSeeder.java` — `@ConfigurationProperties("app.seed.admin")` no record aninhado
    `AdminSeedProperties(name, email, password)`.

**Exemplo — como o `application.yml` chega no record:**

```yaml
app:
  auth:
    access-token-ttl-minutes: 15     # ou a variável de ambiente APP_AUTH_ACCESS_TOKEN_TTL_MINUTES=15
    refresh-token-ttl-days: 30
```

```java
@ConfigurationProperties("app.auth")
public record AuthProperties(int accessTokenTtlMinutes, int refreshTokenTtlDays) {}

// Uso: injeta como qualquer bean
@Component
@RequiredArgsConstructor
public class CreateAccessToken {
    private final AuthProperties props;
    // props.accessTokenTtlMinutes() → 15
}
```

**Exemplos das variações relacionadas:**

```java
// @DefaultValue: valor quando a propriedade não existe no yml/ambiente
// @Validated + restrições: valida na SUBIDA da aplicação (valor inválido = a aplicação não sobe)
@ConfigurationProperties("app.auth")
@Validated
public record AuthProperties(
    @DefaultValue("15") @Min(1) int accessTokenTtlMinutes,   // ausente → 15; "0" → erro na inicialização
    @DefaultValue("30") @Min(1) int refreshTokenTtlDays
) {}
```

```java
// @DurationUnit / @DataSizeUnit: tipos ricos em vez de int
@ConfigurationProperties("app.auth")
public record AuthProperties(
    @DurationUnit(ChronoUnit.MINUTES) Duration accessTokenTtl,   // "15" → 15 min; "2h" ou "PT30M" também valem
    @DurationUnit(ChronoUnit.DAYS) Duration refreshTokenTtl,
    @DataSizeUnit(DataUnit.MEGABYTES) DataSize maxUpload         // "10" → 10 MB; "512KB" também vale
) {}
// Uso: Instant.now().plus(props.accessTokenTtl())  — sem conversão manual de unidade
```

```java
// @NestedConfigurationProperty: um campo cujo tipo é uma classe de OUTRO arquivo (não aninhada).
// O binding funciona sem ela; ela serve para o gerador de metadados oferecer autocomplete
// de app.mail.smtp.host, app.mail.smtp.port... na IDE.
@ConfigurationProperties("app.mail")
public class MailProperties {
    @NestedConfigurationProperty
    private SmtpSettings smtp = new SmtpSettings();
    // getters/setters
}
```

---

## 4. Spring Core / Context (beans e configuração)

### `@Component` — `org.springframework.stereotype`

- **O que faz:** marca a classe como bean. O component scan a encontra, o Spring cria **uma instância (singleton)** e
  injeta suas dependências pelo construtor.
- **Onde pode ser usada:** classe.
- **Parâmetros:** `value` — nome do bean (padrão: nome da classe com a primeira letra minúscula, ex.: `createProduct`).
- **Variações (especializações):** `@Service`, `@Repository` (também traduz exceções de persistência),
  `@Controller`/`@RestController`, `@Configuration`, `@ControllerAdvice`/`@RestControllerAdvice`. Funcionalmente são
  `@Component` com significado extra.
- **Escopo:** muda com `@Scope("prototype")`, `@RequestScope` etc. (não usados aqui).
- **No projeto:** em todos os casos de uso (`api/*/commands/*.java`, `api/*/queries/*.java`), no
  `AuthInterceptor`, no `CurrentUserArgumentResolver` e no `AdminUserSeeder`. O projeto prefere `@Component` a
  `@Service` porque cada classe é um caso de uso (command/query) com um método `handle`.

**Exemplos das especializações:**

```java
@Component      public class CreateProduct { ... }        // genérico (o padrão do projeto)
@Service        public class CheckoutService { ... }      // regra de negócio: mesmo efeito, só semântica
@Repository     public class LegacyProductDao { ... }     // DAO escrito à mão: SQLException vira DataAccessException
@Configuration  public class WebConfig { ... }            // declara beans / configura o framework
@Controller     public class PageController { ... }       // métodos retornam o nome de uma view (HTML)
@RestController public class ProductController { ... }    // métodos retornam o corpo (JSON)
@RestControllerAdvice public class GlobalExceptionHandler { ... }  // tratamento global de erros
```

> As interfaces do Spring Data (`ProductRepository extends JpaRepository`) **não** precisam de `@Repository`:
> o Spring Data já as registra e aplica a tradução de exceções.

**Exemplos de nome e escopo:**

```java
@Component("productCreator")     // nome explícito → pode ser escolhido com @Qualifier("productCreator")
public class CreateProduct { ... }

@Component
@Scope("prototype")              // uma instância NOVA a cada injeção (o padrão "singleton" é uma só)
public class CsvExporter { ... } // útil quando o objeto guarda estado de um uso só

@Component
@RequestScope                    // uma instância por requisição HTTP; quem injeta recebe um proxy
public class RequestContext {    // que aponta para a instância da requisição corrente
    private String correlationId;
}
```

### `@Configuration` — `org.springframework.context.annotation`

- **O que faz:** marca uma classe que **declara beans** (métodos `@Bean`) ou personaliza o framework (ex.:
  implementando `WebMvcConfigurer`). Também é um `@Component`.
- **Onde pode ser usada:** classe.
- **Parâmetros:**
  - `value`: nome do bean;
  - `proxyBeanMethods` (padrão `true`): com `true`, a classe é proxiada e chamar um método `@Bean` de dentro de
    outro devolve o singleton já criado; com `false` ("lite mode") cada chamada cria um objeto novo, mas a
    inicialização é mais leve.
- **No projeto:**
  - `api/common/config/PasswordConfig.java` — declara o `PasswordEncoder`;
  - `api/common/config/WebConfig.java` — registra o `AuthInterceptor` em `/api/**` e o resolver de `@CurrentUser`.

**Exemplo — `proxyBeanMethods` na prática:**

```java
@Configuration   // proxyBeanMethods = true (padrão)
public class ClockConfig {
    @Bean Clock clock() { return Clock.systemUTC(); }

    @Bean TokenFactory tokenFactory() {
        return new TokenFactory(clock());   // o proxy intercepta: devolve o MESMO bean "clock"
    }
}

@Configuration(proxyBeanMethods = false)   // "lite mode": sem proxy, sobe mais rápido
public class ClockConfig {
    @Bean Clock clock() { return Clock.systemUTC(); }

    @Bean TokenFactory tokenFactory(Clock clock) {   // receba por PARÂMETRO, não chamando clock()
        return new TokenFactory(clock);              // chamar clock() aqui criaria um Clock fora do Spring
    }
}
```

**Exemplo — personalizar o framework (o caso do `WebConfig`):**

```java
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {
    private final AuthInterceptor authInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
            .addPathPatterns("/api/**")
            .excludePathPatterns("/api/health");   // variação: rotas onde o interceptor não roda
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {   // outra personalização comum
        registry.addMapping("/api/**").allowedOrigins("http://localhost:3000");
    }
}
```

### `@Bean` — `org.springframework.context.annotation`

- **O que faz:** o objeto retornado pelo método vira um bean do Spring. Útil para classes que você não pode anotar
  (de bibliotecas), como `BCryptPasswordEncoder`.
- **Onde pode ser usada:** métodos (normalmente dentro de `@Configuration`).
- **Parâmetros:**
  - `value`/`name`: nome(s) do bean (padrão: nome do método);
  - `initMethod` / `destroyMethod`: métodos chamados ao criar/destruir;
  - `autowireCandidate` (padrão `true`): se pode ser injetado por tipo;
  - `defaultCandidate`, `bootstrap`: ajustes mais avançados.
- **Combina com:** `@Primary`, `@Qualifier`, `@Scope`, `@Conditional...`, `@ConfigurationProperties`.
- **No projeto:** `api/common/config/PasswordConfig.java` — `passwordEncoder()` retorna `new BCryptPasswordEncoder()`.

**Exemplos das combinações:**

```java
@Configuration
public class PasswordConfig {

    @Bean
    @Primary                                   // escolhido quando houver mais de um PasswordEncoder
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean("legacyEncoder")                     // nome explícito (sem ele, o nome seria "legacyEncoder" do método mesmo)
    PasswordEncoder legacyEncoder() {
        return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
}

// Quem injeta:
public Login(PasswordEncoder encoder,                                   // recebe o @Primary (BCrypt)
             @Qualifier("legacyEncoder") PasswordEncoder legacy) { ... } // recebe o nomeado
// Sem @Primary e sem @Qualifier, a aplicação não sobe: "expected single matching bean but found 2".
```

> Com `@RequiredArgsConstructor`, um `@Qualifier` no **campo** não vai para o construtor gerado, a menos que o
> `lombok.config` tenha `lombok.copyableAnnotations += org.springframework.beans.factory.annotation.Qualifier`.

```java
// Condicionais: o bean só existe se a condição for verdadeira
@Bean
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
MailSender smtpMailSender() { ... }            // só com app.mail.enabled=true

@Bean
@ConditionalOnMissingBean(MailSender.class)    // "fallback": só se ninguém mais declarou um MailSender
MailSender logOnlyMailSender() { ... }

@Bean
@Profile("local")                              // só com o profile "local" ativo (SPRING_PROFILES_ACTIVE=local)
FakeDataSeeder fakeDataSeeder() { ... }

// Escopo
@Bean
@Scope("prototype")                            // um objeto novo a cada injeção
CsvWriter csvWriter() { return new CsvWriter(); }

// Binding de propriedades em um objeto de biblioteca
@Bean
@ConfigurationProperties("app.http")           // app.http.timeout=5s → httpSettings.setTimeout(5s)
HttpClientSettings httpSettings() { return new HttpClientSettings(); }

// Ciclo de vida
@Bean(initMethod = "start", destroyMethod = "stop")   // chama start() ao criar e stop() ao desligar
Worker worker() { return new Worker(); }
```

### `@Autowired` — `org.springframework.beans.factory.annotation`

- **O que faz:** pede ao Spring para injetar um bean.
- **Onde pode ser usada:** construtor, campo, método setter (ou qualquer método), parâmetro.
- **Parâmetros:** `required` (padrão `true`): se `false`, não falha quando não houver bean.
- **Observação:** desde o Spring 4.3, uma classe com **um único construtor** recebe injeção nele sem precisar de
  `@Autowired`. Por isso o código de produção não usa `@Autowired`: usa construtor (gerado pelo
  `@RequiredArgsConstructor` ou escrito à mão, como em `Login`). Injeção em campo é desaconselhada em produção (não
  dá para usar `final`, dificulta testes), mas é comum e aceitável em testes, onde o JUnit cria a classe.
- **No projeto:** `test/IntegrationTest.java` — campos `MockMvc mvc`, `JdbcTemplate jdbc`,
  `CreateAdminUser createAdminUser`.

**Exemplos das formas de injeção:**

```java
// 1. Construtor — a preferida. Com um único construtor, o @Autowired é dispensável.
@Component
public class Login {
    private final UserRepository users;
    public Login(UserRepository users) { this.users = users; }
}

// 2. Campo — só em testes (o campo não pode ser final, e fora do Spring ficaria null)
@Autowired MockMvc mvc;

// 3. Setter ou qualquer método
@Autowired
void setClock(Clock clock) { this.clock = clock; }

// 4. Dependência opcional
@Autowired(required = false)
MailSender mailSender;                                        // fica null se não houver bean
// formas mais explícitas da mesma ideia:
public Notifier(Optional<MailSender> mailSender) { ... }      // Optional.empty() se não houver
public Notifier(ObjectProvider<MailSender> mailSender) { ... }// mailSender.getIfAvailable()

// 5. Todos os beans de um tipo
public Checkout(List<PaymentGateway> gateways) { ... }        // injeta todas as implementações
public Checkout(Map<String, PaymentGateway> gateways) { ... } // chave = nome do bean
```

### `@EnableScheduling` — `org.springframework.scheduling.annotation`

- **O que faz:** liga o processamento de `@Scheduled`. Sem ela, métodos `@Scheduled` são simplesmente ignorados.
- **Onde pode ser usada:** classe `@Configuration` (aqui, na classe principal).
- **Parâmetros:** nenhum.
- **No projeto:** `api/Application.java`.

**Exemplo — ligar/desligar o agendamento por configuração** (útil para não rodar jobs em testes):

```java
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
class SchedulingConfig {}
// e removê-la de Application. Nos testes: @SpringBootTest(properties = "app.scheduling.enabled=false")
```

### `@Scheduled` — `org.springframework.scheduling.annotation`

- **O que faz:** executa o método periodicamente em uma thread de agendamento.
- **Onde pode ser usada:** métodos de beans, sem parâmetros (ou com parâmetros especiais em casos avançados) e,
  normalmente, retorno `void`.
- **Parâmetros (use um modo de disparo):**
  - `cron`: expressão cron do Spring com **6 campos**: `segundo minuto hora dia-do-mês mês dia-da-semana`.
    Também aceita macros como `@daily`, `@hourly`;
  - `zone`: fuso da expressão cron (padrão: fuso do servidor);
  - `fixedRate` / `fixedRateString`: intervalo entre **inícios** de execuções;
  - `fixedDelay` / `fixedDelayString`: intervalo entre o **fim** de uma e o início da próxima;
  - `initialDelay` / `initialDelayString`: espera antes da primeira execução;
  - `timeUnit` (padrão `MILLISECONDS`): unidade dos valores numéricos;
  - `scheduler`: qual `TaskScheduler` usar.
  - Os `...String` aceitam placeholders: `@Scheduled(cron = "${app.prune.cron}")`.
- **No projeto:** `api/modules/auth/commands/PruneExpiredTokens.java` — `@Scheduled(cron = "0 0 3 * * *")`, ou seja,
  todo dia às 03:00:00, apaga access e refresh tokens vencidos. Também é `@Transactional`.

**Exemplos de cada modo de disparo:**

```java
// cron: "segundo minuto hora dia-do-mês mês dia-da-semana"
@Scheduled(cron = "0 0 3 * * *")                    // todo dia às 03:00:00 (o do projeto)
@Scheduled(cron = "0 */15 * * * *")                 // a cada 15 min: hh:00, hh:15, hh:30, hh:45
@Scheduled(cron = "0 0 9 * * MON-FRI", zone = "America/Sao_Paulo")   // 09:00 de Brasília, dias úteis
@Scheduled(cron = "0 0 0 1 * *")                    // à meia-noite do dia 1 de cada mês
@Scheduled(cron = "@daily")                         // macro: todo dia à meia-noite (@hourly, @weekly...)

// fixedRate: mede de INÍCIO a INÍCIO
@Scheduled(fixedRate = 5, timeUnit = TimeUnit.MINUTES)   // começa às 10:00, 10:05, 10:10...

// fixedDelay: mede do FIM de uma ao início da próxima
@Scheduled(fixedDelay = 10_000)                     // termina 10:00:07 → próxima 10:00:17

// initialDelay: espera antes da primeira
@Scheduled(fixedDelay = 60_000, initialDelay = 30_000)   // 1ª execução 30 s após subir

// Versões String: aceitam placeholders e Duration ISO-8601
@Scheduled(cron = "${app.prune.cron:0 0 3 * * *}")       // do yml, com padrão após os ":"
@Scheduled(fixedDelayString = "PT30S")                   // 30 segundos
@Scheduled(cron = "-")                                   // "-" desliga o job (útil via placeholder)
```

> Diferença prática entre `fixedRate` e `fixedDelay`: se o job demora 7 min e o intervalo é 5 min, com
> `fixedRate` a próxima execução já está "atrasada" e começa assim que a anterior termina (o agendador padrão
> tem uma thread só, então não há sobreposição); com `fixedDelay` sempre há 5 min de folga entre elas.

---

## 5. Spring Web MVC (controllers e HTTP)

### `@RestController` — `org.springframework.web.bind.annotation`

- **O que faz:** `@Controller` + `@ResponseBody`. Os métodos atendem requisições HTTP e o retorno é **serializado
  direto no corpo** (JSON via Jackson — aqui em `snake_case`, configurado no `application.yml`), em vez de ser o
  nome de uma view/template.
- **Onde pode ser usada:** classe.
- **Parâmetros:** `value` — nome do bean.
- **No projeto:** `api/modules/auth/AuthController.java` e `api/modules/product/ProductController.java`.

**Exemplo — `@RestController` vs. `@Controller`:**

```java
@RestController                       // o do projeto
public class ProductController {
    @GetMapping("/api/products/{productId}")
    public ProductResponse show(...) { ... }   // vira JSON: {"id": 1, "name": "Camiseta", ...}
}

// Equivalente por extenso:
@Controller
@ResponseBody
public class ProductController { ... }

// @Controller sem @ResponseBody: o retorno String é o NOME de uma view (ex.: templates/home.html)
@Controller
public class PageController {
    @GetMapping("/") String home() { return "home"; }                      // renderiza home.html
    @GetMapping("/ping") @ResponseBody String ping() { return "pong"; }    // corpo literal "pong"
}
```

### `@RequestMapping` — `org.springframework.web.bind.annotation`

- **O que faz:** mapeia requisições para um controller/método. Na **classe**, define o prefixo comum de todas as
  rotas; no **método**, define a rota específica.
- **Onde pode ser usada:** classe e método.
- **Parâmetros:**
  - `value`/`path`: caminho(s), com variáveis (`/{productId}`) e curingas (`/**`);
  - `method`: verbos HTTP (`RequestMethod.GET`...). Sem ele, aceita todos;
  - `params`: exige/proíbe query params (`"page"`, `"!debug"`, `"type=x"`);
  - `headers`: exige cabeçalhos;
  - `consumes`: `Content-Type` aceito (ex.: `MediaType.APPLICATION_JSON_VALUE`);
  - `produces`: `Content-Type` produzido;
  - `name`: nome do mapeamento;
  - `version` (Spring 7+): versão de API.
- **No projeto:** `@RequestMapping("/api/auth")` em `AuthController` e `@RequestMapping("/api/products")` em
  `ProductController`.

**Exemplos de cada parâmetro:**

```java
// value/path: na classe é prefixo; no método completa a rota
@RequestMapping("/api/products")                       // classe
@RequestMapping({"/api/products", "/api/catalog"})     // dois prefixos para os mesmos métodos

// method: sem ele, o método atende QUALQUER verbo
@RequestMapping(path = "/{productId}", method = RequestMethod.GET)          // = @GetMapping("/{productId}")
@RequestMapping(path = "/ping", method = {RequestMethod.GET, RequestMethod.HEAD})

// Curingas e regex na rota
@GetMapping("/files/**")                               // /files/a, /files/a/b/c.png...
@GetMapping("/sku/{sku:[A-Z0-9-]+}")                   // só casa se o SKU bater com a regex; senão 404

// params: escolhe o método pela query string
@GetMapping(path = "/export", params = "format=csv")   // GET /export?format=csv
@GetMapping(path = "/export", params = "format=xlsx")  // GET /export?format=xlsx (outro método)
@GetMapping(path = "/export", params = "!format")      // GET /export (sem o parâmetro)

// headers: exige um cabeçalho (ou valor)
@PostMapping(path = "/import", headers = "X-Import-Key")

// consumes: Content-Type aceito → outro tipo dá 415 Unsupported Media Type
@PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)

// produces: Content-Type gerado → Accept incompatível dá 406 Not Acceptable
@GetMapping(path = "/{productId}", produces = MediaType.APPLICATION_JSON_VALUE)
@GetMapping(path = "/{productId}", produces = "text/csv")   // mesma rota, outro formato, outro método

// version (Spring 7+): exige configurar a estratégia em WebMvcConfigurer.configureApiVersioning
// (por header, query param, path ou media type)
@GetMapping(path = "/{productId}", version = "2")      // ex.: header API-Version: 2
```

### `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping` — `org.springframework.web.bind.annotation`

- **O que fazem:** atalhos de `@RequestMapping(method = ...)` para um verbo específico. Existe também
  `@PatchMapping` (não usado aqui).
- **Onde podem ser usadas:** métodos.
- **Parâmetros:** os mesmos de `@RequestMapping` exceto `method`: `value`/`path`, `params`, `headers`, `consumes`,
  `produces`, `name`, `version`. Sem caminho, usam o prefixo da classe.
- **No projeto:**
  | Anotação | Rota final | Método |
  |---|---|---|
  | `@PostMapping("/register")` | `POST /api/auth/register` | `AuthController.register` |
  | `@PostMapping("/login")` | `POST /api/auth/login` | `AuthController.login` |
  | `@PostMapping("/token/refresh")` | `POST /api/auth/token/refresh` | `AuthController.refresh` |
  | `@PostMapping("/logout")` | `POST /api/auth/logout` | `AuthController.logout` |
  | `@GetMapping("/me")` | `GET /api/auth/me` | `AuthController.me` |
  | `@PutMapping("/password")` | `PUT /api/auth/password` | `AuthController.changePassword` |
  | `@GetMapping` | `GET /api/products` | `ProductController.index` |
  | `@GetMapping("/{productId}")` | `GET /api/products/{productId}` | `ProductController.show` |
  | `@PostMapping` | `POST /api/products` | `ProductController.store` |
  | `@PutMapping("/{productId}")` | `PUT /api/products/{productId}` | `ProductController.update` |
  | `@DeleteMapping("/{productId}")` | `DELETE /api/products/{productId}` | `ProductController.destroy` |
  | `@PostMapping("/{productId}/variants")` | `POST /api/products/{productId}/variants` | `ProductController.storeVariant` |
  | `@PutMapping("/{productId}/variants/{variantId}")` | `PUT .../variants/{variantId}` | `ProductController.updateVariant` |
  | `@DeleteMapping("/{productId}/variants/{variantId}")` | `DELETE .../variants/{variantId}` | `ProductController.destroyVariant` |

**Exemplo — `@PatchMapping` (a variação que falta) e a diferença para PUT:**

```java
// PUT: substitui o recurso inteiro — o cliente manda todos os campos (é o que o projeto faz)
@AdminOnly
@PutMapping("/{productId}")
public ProductResponse update(@PathVariable Long productId, @Valid @RequestBody UpdateProductRequest request)

// PATCH: atualização parcial — só os campos enviados mudam
@AdminOnly
@PatchMapping("/{productId}")
public ProductResponse patch(@PathVariable Long productId, @RequestBody Map<String, Object> changes)
// PATCH /api/products/1  {"description": "Nova descrição"}  → name fica como estava
```

### `@PathVariable` — `org.springframework.web.bind.annotation`

- **O que faz:** pega um trecho da URL (`{productId}`) e converte para o tipo do parâmetro (`Long`). Se a conversão
  falhar (`/api/products/abc`), o Spring lança `MethodArgumentTypeMismatchException`, tratada no
  `GlobalExceptionHandler`.
- **Onde pode ser usada:** parâmetros de métodos de controller.
- **Parâmetros:**
  - `value`/`name`: nome da variável na rota. Pode ser omitido quando o nome do parâmetro Java é igual (o projeto
    compila com `-parameters`, padrão do Spring Boot);
  - `required` (padrão `true`).
- **No projeto:** `ProductController` — `@PathVariable Long productId`, `@PathVariable Long variantId`.

**Exemplos de variações:**

```java
// Nome Java igual ao da rota: o nome pode ser omitido (o do projeto)
@GetMapping("/{productId}")
public ProductResponse show(@PathVariable Long productId)

// Nome diferente: informe o da rota
@GetMapping("/{id}")
public ProductResponse show(@PathVariable("id") Long productId)

// Várias variáveis
@PutMapping("/{productId}/variants/{variantId}")
public VariantResponse updateVariant(@PathVariable Long productId, @PathVariable Long variantId, ...)

// Opcional: duas rotas apontando para o mesmo método
@GetMapping({"/categories", "/categories/{slug}"})
public List<ProductSummaryResponse> byCategory(@PathVariable(required = false) String slug)   // null em /categories

// Todas as variáveis em um mapa
@GetMapping("/{productId}/variants/{variantId}")
public VariantResponse show(@PathVariable Map<String, String> vars)   // {productId=1, variantId=7}
```

Conversão: `GET /api/products/42` → `productId = 42L`; `GET /api/products/abc` → falha de conversão → 404 pelo
`GlobalExceptionHandler`.

### `@RequestParam` — `org.springframework.web.bind.annotation`

- **O que faz:** lê um parâmetro da query string (`?search=x&page=2`) ou de formulário e converte para o tipo.
- **Onde pode ser usada:** parâmetros de métodos de controller.
- **Parâmetros:**
  - `value`/`name`: nome do parâmetro (omitível se igual ao nome Java);
  - `required` (padrão `true`): ausente → 400;
  - `defaultValue`: valor usado quando ausente/vazio (e torna `required` implicitamente `false`). É sempre `String`
    e é convertido para o tipo.
  - Variação: `@RequestParam Map<String, String>` recebe todos os parâmetros.
- **No projeto:** `ProductController.index` —
  `@RequestParam(required = false) String search`, `@RequestParam(defaultValue = "1") int page`,
  `@RequestParam(defaultValue = "20") int size`.

**Exemplos de variações (com a URL que cada uma atende):**

```java
// GET /api/products?search=camisa&page=2
@RequestParam(required = false) String search    // ausente → null
@RequestParam Optional<String> search            // ausente → Optional.empty() (mesmo efeito, mais explícito)
@RequestParam(defaultValue = "1") int page       // ausente → 1; "?page=" (vazio) → 1 também
@RequestParam int page                           // ausente → 400 (MissingServletRequestParameterException)
@RequestParam("q") String search                 // a URL usa ?q=..., o Java chama de search

// Lista: GET /api/products?ids=1&ids=2&ids=3  ou  ?ids=1,2,3
@RequestParam List<Long> ids                     // [1, 2, 3]

// Todos os parâmetros: GET /api/products?color=azul&size=M
@RequestParam Map<String, String> filters        // {color=azul, size=M}

// Parâmetro repetido: GET /api/products?tag=promo&tag=verao
@RequestParam MultiValueMap<String, String> params   // {tag=[promo, verao]}

// Upload de arquivo (formulário multipart)
@PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
public void importCsv(@RequestParam MultipartFile file) { ... }
```

### `@RequestBody` — `org.springframework.web.bind.annotation`

- **O que faz:** desserializa o corpo da requisição (JSON) para o objeto do parâmetro, usando o Jackson. JSON
  malformado gera `HttpMessageNotReadableException` (tratada como 400 no `GlobalExceptionHandler`).
- **Onde pode ser usada:** parâmetros de métodos de controller (um por método).
- **Parâmetros:** `required` (padrão `true`): com `false`, corpo vazio vira `null`.
- **Combina com:** `@Valid`/`@Validated` para validar o objeto.
- **No projeto:** todos os endpoints de escrita, ex.: `store(@Valid @RequestBody CreateProductRequest request)`. Em
  `AuthController.logout` é `@RequestBody(required = false) LogoutRequest request`, porque o corpo do logout é
  opcional.

**Exemplos de variações:**

```java
// Obrigatório + validado (o padrão dos endpoints de escrita)
@PostMapping
public ProductResponse store(@Valid @RequestBody CreateProductRequest request)
// POST sem corpo → 400; corpo com "name": "" → 422 com o erro do campo

// Opcional (o do logout)
@PostMapping("/logout")
public void logout(@RequestBody(required = false) LogoutRequest request)
// POST sem corpo → request == null; com {"refresh_token": "..."} → preenchido

// Corpo que é um array JSON: [{"sku": "A"}, {"sku": "B"}]
@PostMapping("/{productId}/variants/bulk")
public void bulk(@PathVariable Long productId, @RequestBody List<@Valid VariantRequest> variants)
// Atenção: aqui a validação dos itens é a "method validation" do Spring 6.1+, que lança
// HandlerMethodValidationException (não MethodArgumentNotValidException). O GlobalExceptionHandler trata as
// duas com o mesmo formato: 422 com erros como "variants[1].sku" (parâmetro, índice do item e campo).

// Corpo cru, sem desserializar
@PostMapping("/webhook")
public void webhook(@RequestBody String rawJson)          // útil para conferir assinatura do payload
```

### `@ResponseStatus` — `org.springframework.web.bind.annotation`

- **O que faz:** define o status HTTP da resposta de sucesso (o padrão é `200 OK`).
- **Onde pode ser usada:**
  - método de controller ou de `@ExceptionHandler` → status da resposta;
  - classe de exceção → status quando essa exceção escapa do controller.
- **Parâmetros:**
  - `value`/`code`: um `HttpStatus`;
  - `reason`: mensagem; **cuidado**: com `reason` o Spring usa `response.sendError`, e o corpo deixa de ser o seu
    retorno.
- **No projeto:** `@ResponseStatus(HttpStatus.CREATED)` (201) em `register`, `store`, `storeVariant` e
  `@ResponseStatus(HttpStatus.NO_CONTENT)` (204) em `logout`, `destroy`, `destroyVariant`.
- **Alternativa:** retornar `ResponseEntity<T>` quando o status depende da lógica (como faz o
  `GlobalExceptionHandler`).

**Exemplos de variações:**

```java
// Em método: status fixo de sucesso
@PostMapping
@ResponseStatus(HttpStatus.CREATED)                 // 201 + ProductResponse no corpo
public ProductResponse store(...)

@DeleteMapping("/{productId}")
@ResponseStatus(HttpStatus.NO_CONTENT)              // 204, sem corpo (método void)
public void destroy(...)

// Em classe de exceção: status quando a exceção escapa do controller
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ProductNotFoundException extends RuntimeException { }
// O @ExceptionHandler(Exception.class) do GlobalExceptionHandler captura a exceção antes do Spring, mas
// lê essa anotação e responde 404 (mensagem = reason, ou a mensagem da exceção). Mesmo assim, o padrão do
// projeto é ApiException, que leva status e mensagem sem precisar de uma classe por erro.

// Armadilha do reason
@ResponseStatus(code = HttpStatus.BAD_REQUEST, reason = "Dados inválidos")
public ProductResponse store(...)   // o ProductResponse é DESCARTADO: o corpo vira a página de erro padrão
```

**Exemplo da alternativa `ResponseEntity`:**

```java
// Status + header que dependem do resultado
@PostMapping
public ResponseEntity<ProductResponse> store(@Valid @RequestBody CreateProductRequest request) {
    ProductResponse created = createProduct.handle(request);
    return ResponseEntity
        .created(URI.create("/api/products/" + created.id()))   // 201 + header Location
        .body(created);
}

// Status que varia (hipotético: um find que devolve Optional)
@GetMapping("/{productId}")
public ResponseEntity<ProductResponse> show(@PathVariable Long productId) {
    return findProduct.handle(productId)
        .map(ResponseEntity::ok)                      // 200
        .orElseGet(() -> ResponseEntity.notFound().build());   // 404
}
```

### `@RestControllerAdvice` — `org.springframework.web.bind.annotation`

- **O que faz:** `@ControllerAdvice` + `@ResponseBody`. Uma classe cujos métodos `@ExceptionHandler` (e também
  `@InitBinder`/`@ModelAttribute`) valem **para todos os controllers** — tratamento global de erros com retorno em
  JSON.
- **Onde pode ser usada:** classe.
- **Parâmetros (para limitar o alcance):** `basePackages`/`value`, `basePackageClasses`, `assignableTypes`,
  `annotations` (ex.: só controllers com certa anotação). Sem parâmetros, vale para todos.
- **No projeto:** `api/common/exception/GlobalExceptionHandler.java`.

**Exemplos de alcance:**

```java
@RestControllerAdvice                                                   // todos os controllers (o do projeto)
@RestControllerAdvice(basePackages = "noleto.vinicius.a.everything.store.api.modules.product")   // só os desse pacote
@RestControllerAdvice(assignableTypes = ProductController.class)       // só esse controller
@RestControllerAdvice(annotations = AdminOnly.class)                   // só controllers cuja CLASSE tem @AdminOnly

// Vários advices: @Order define qual é consultado primeiro
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = ProductController.class)
public class ProductExceptionHandler { ... }   // vence o GlobalExceptionHandler para ProductController
```

### `@ExceptionHandler` — `org.springframework.web.bind.annotation`

- **O que faz:** o método trata as exceções dos tipos indicados (e subclasses) e produz a resposta. Vence o handler
  com o tipo **mais específico**; por isso `@ExceptionHandler(Exception.class)` funciona como "pega tudo" (500).
- **Onde pode ser usada:** métodos dentro de `@ControllerAdvice`/`@RestControllerAdvice` (global) ou dentro de um
  controller (local, só para ele).
- **Parâmetros:**
  - `value`/`exception`: tipos tratados. Se omitido, usa o tipo do parâmetro do método;
  - `produces` (Spring 6.2+): tipos de mídia da resposta.
- **No projeto (`GlobalExceptionHandler`):**
  | Exceção | Quando ocorre | Status |
  |---|---|---|
  | `ApiException` | regra de negócio do projeto | o status da exceção |
  | `MethodArgumentNotValidException` | `@Valid` falhou | 422 com erros por campo |
  | `HttpMessageNotReadableException` | JSON malformado | 400 |
  | `MethodArgumentTypeMismatchException` | `@PathVariable`/`@RequestParam` não converte (ex.: `/api/products/abc`) | 404 |
  | `NoResourceFoundException` | rota inexistente | 404 |
  | `HttpRequestMethodNotSupportedException` | verbo errado na rota | 405 |
  | `DataIntegrityViolationException` | violação de constraint no banco | 409 |
  | `PessimisticLockingFailureException` | conflito de lock | 409 |
  | `HandlerMethodValidationException` | restrição direto em parâmetro (`@RequestParam @Min(1) int page`) ou em item de lista no corpo | 422 com erros por parâmetro/item |
  | `Exception` | qualquer outro erro | o status que a exceção declara; senão 500 |

  O pega-tudo (`Exception`) não responde 500 às cegas. Antes ele verifica duas coisas:
  - exceções do Spring que já carregam um status (interface `org.springframework.web.ErrorResponse`): parâmetro
    obrigatório ausente → 400, `Content-Type` não aceito → 415, `Accept` impossível → 406,
    `ResponseStatusException` → o status dela (com o `reason` como mensagem);
  - classes de exceção anotadas com `@ResponseStatus` → o status da anotação.

  Só o que sobra (erro de fato inesperado) vira 500, é logado com stack trace e responde uma mensagem genérica,
  sem vazar detalhes internos. Os testes desses casos estão em `test/common/exception/ErrorHandlingApiTest.java`.

**Exemplos de variações:**

```java
// Tipo explícito (o padrão do projeto)
@ExceptionHandler(ApiException.class)
public ResponseEntity<ErrorResponse> handle(ApiException ex) { ... }

// Tipo inferido do parâmetro (sem value)
@ExceptionHandler
public ResponseEntity<ErrorResponse> handle(ApiException ex) { ... }

// Vários tipos no mesmo método → o parâmetro é o supertipo comum
@ExceptionHandler({DataIntegrityViolationException.class, PessimisticLockingFailureException.class})
public ResponseEntity<ErrorResponse> conflict(Exception ex) { ... }   // 409 para os dois

// Status por @ResponseStatus em vez de ResponseEntity
@ExceptionHandler(HttpMessageNotReadableException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ErrorResponse badJson(HttpMessageNotReadableException ex) { ... }

// Parâmetros extras que o método pode receber
@ExceptionHandler(Exception.class)
public ResponseEntity<ErrorResponse> unexpected(Exception ex, HttpServletRequest request) {
    log.error("Erro em {} {}", request.getMethod(), request.getRequestURI(), ex);
    ...
}

// Local: dentro de um controller, vale só para ele e tem prioridade sobre o global
@RestController
public class ProductController {
    @ExceptionHandler(CsvParseException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse badCsv(CsvParseException ex) { ... }
}
```

"Mais específico vence": uma `ApiException` (que é `RuntimeException`) cai em `@ExceptionHandler(ApiException.class)`,
e não em `@ExceptionHandler(Exception.class)`, porque `ApiException` está mais perto na hierarquia.

---

## 6. Spring Transaction

### `@Transactional` — `org.springframework.transaction.annotation`

> O projeto usa a do **Spring** (`org.springframework.transaction.annotation.Transactional`), não a
> `jakarta.transaction.Transactional`. A do Spring tem mais opções (`readOnly`, `propagation` completa,
> `isolation`, `timeout`).

- **O que faz:** abre uma transação de banco antes do método e faz **commit** ao final ou **rollback** se sair
  uma exceção. Dentro dela, o `EntityManager` é o mesmo: entidades carregadas ficam "gerenciadas" e mudanças nelas
  são gravadas no commit (*dirty checking*), sem precisar chamar `save`.
- **Onde pode ser usada:** métodos públicos de beans ou na classe (vale para todos os métodos públicos). Funciona
  via proxy: chamada interna (`this.x()`) não passa pela transação.
- **Parâmetros:**
  - `readOnly` (padrão `false`): dica de somente leitura. O Hibernate desliga o *dirty checking* e o flush, e o
    driver pode otimizar;
  - `propagation` (padrão `REQUIRED`): o que fazer se já existe uma transação:
    | Valor | Comportamento |
    |---|---|
    | `REQUIRED` | usa a existente ou cria uma nova |
    | `REQUIRES_NEW` | sempre cria uma nova, suspendendo a atual |
    | `MANDATORY` | **exige** uma existente; se não houver, lança exceção |
    | `SUPPORTS` | usa se houver; se não, roda sem transação |
    | `NOT_SUPPORTED` | suspende a atual e roda sem transação |
    | `NEVER` | lança exceção se houver transação |
    | `NESTED` | savepoint dentro da atual (rollback parcial) |
  - `isolation` (padrão `DEFAULT` do banco): `READ_UNCOMMITTED`, `READ_COMMITTED`, `REPEATABLE_READ`, `SERIALIZABLE`;
  - `timeout` / `timeoutString`: segundos até abortar;
  - `rollbackFor` / `rollbackForClassName`: exceções extras que causam rollback. **Por padrão só
    `RuntimeException` e `Error` fazem rollback**; exceções checadas fazem commit;
  - `noRollbackFor` / `noRollbackForClassName`: exceções que não causam rollback;
  - `value`/`transactionManager`: qual gerenciador usar (quando há mais de um);
  - `label`: rótulos descritivos.
- **No projeto (3 variações):**
  - `@Transactional` — commands que escrevem: `CreateProduct`, `UpdateProduct`, `DeleteProduct`,
    `AddProductVariant`, `UpdateProductVariant`, `DeleteProductVariant`, `Register`, `Login`, `Logout`,
    `RefreshSession`, `ChangePassword`, `CreateAdminUser`, `PruneExpiredTokens`;
  - `@Transactional(readOnly = true)` — queries: `ListProducts`, `GetProductById`, `GetAuthenticatedUser`,
    `FindUserByAccessToken`;
  - `@Transactional(propagation = Propagation.MANDATORY)` — passos internos que **só fazem sentido dentro da
    transação de outro caso de uso**: `CreateAccessToken`, `CreateRefreshToken` (dois métodos) e `SetUserPassword`.
    Se alguém chamá-los fora de uma transação, falha na hora em vez de gravar pela metade.
- **Relação com `open-in-view: false`:** o `application.yml` desliga o *Open Session in View*, então
  relacionamentos `LAZY` só podem ser acessados **dentro** de um método transacional. Por isso as queries convertem
  a entidade em DTO antes de retornar.

**Exemplos das 3 variações do projeto, combinadas:**

```java
@Component
@RequiredArgsConstructor
public class Login {                                   // REQUIRED: abre a transação
    @Transactional
    public SessionResponse handle(LoginRequest request) {
        User user = ...;
        IssuedToken refreshToken = createRefreshToken.handle(user.getId());   // participa da MESMA transação
        IssuedToken accessToken = createAccessToken.handle(user.getId(), refreshToken.familyId());   // idem
        return SessionResponse.of(user, accessToken, refreshToken);
        // commit só aqui: ou grava os dois tokens, ou nenhum
    }
}

@Component
public class CreateAccessToken {
    @Transactional(propagation = Propagation.MANDATORY)    // exige transação de quem chamou
    public IssuedToken handle(Long userId, UUID familyId) { ... }
}
// Chamado direto de um controller (sem transação) → IllegalTransactionStateException na hora.

@Component
public class GetProductById {
    @Transactional(readOnly = true)                    // leitura: sem dirty checking nem flush
    public ProductResponse handle(Long productId) {
        return products.findWithVariantsById(productId)
            .map(ProductResponse::from)                // converte DENTRO da transação (open-in-view: false)
            .orElseThrow(() -> ApiException.notFound("Produto não encontrado."));
    }
}
```

**Exemplos das outras propagações:**

```java
// REQUIRES_NEW: o log de auditoria é gravado MESMO se a operação principal fizer rollback
@Component
public class WriteAuditLog {
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handle(String event) { auditRepository.save(new AuditEntry(event)); }
}

@Transactional
public void deleteProduct(Long id) {
    writeAuditLog.handle("delete product " + id);   // commit próprio, imediato
    products.deleteById(id);
    throw new RuntimeException("falhou");           // desfaz o delete, mas o log fica
}

// NESTED: savepoint — falha num item desfaz só ele
@Transactional(propagation = Propagation.NESTED)
public void importLine(String line) { ... }

// SUPPORTS / NOT_SUPPORTED / NEVER
@Transactional(propagation = Propagation.SUPPORTS)       // usa se houver; senão roda sem
@Transactional(propagation = Propagation.NOT_SUPPORTED)  // ex.: chamada HTTP lenta, sem segurar conexão
@Transactional(propagation = Propagation.NEVER)          // erro se for chamado dentro de transação
```

**Exemplos de rollback, isolamento e timeout:**

```java
// Padrão: RuntimeException → rollback; exceção checada → COMMIT (surpreende muita gente)
@Transactional
public void importCsv(InputStream in) throws IOException { ... }   // IOException → grava o que deu tempo

@Transactional(rollbackFor = IOException.class)                    // agora IOException também desfaz
public void importCsv(InputStream in) throws IOException { ... }

@Transactional(noRollbackFor = InvalidCouponException.class)       // grava o pedido mesmo com cupom inválido
public void checkout(...) { ... }

@Transactional(isolation = Isolation.SERIALIZABLE, timeout = 5)    // nível mais forte; aborta após 5 s
public void reserveStock(...) { ... }
```

**Exemplo — na classe, com sobreposição no método:**

```java
@Component
@Transactional(readOnly = true)        // vale para todos os métodos públicos
public class ProductQueries {
    public ProductResponse byId(Long id) { ... }          // readOnly
    @Transactional                                        // sobrepõe: escrita
    public void incrementViews(Long id) { ... }
}
```

**Armadilhas comuns, com exemplo:**

```java
// 1. Chamada interna ignora a anotação (não passa pelo proxy)
@Component
public class Checkout {
    public void handle() {
        this.save();          // NENHUMA transação é aberta aqui
    }
    @Transactional
    public void save() { ... }
}

// 2. Exceção engolida em transação REQUIRED interna
@Transactional
public void outer() {
    try {
        inner.handle();       // @Transactional (REQUIRED) e lança RuntimeException
    } catch (RuntimeException e) {
        // a transação já foi marcada como "rollback-only" pelo inner
    }
}   // no commit: UnexpectedRollbackException — nada é gravado
```

---

## 7. Spring Data JPA (repositórios)

Os repositórios são interfaces que estendem `JpaRepository<Entidade, Id>`; o Spring gera a implementação. Métodos
como `findByEmail` podem ser derivados do nome, e as anotações abaixo personalizam o que o nome não expressa.

### `@Query` — `org.springframework.data.jpa.repository`

- **O que faz:** define a consulta do método do repositório em vez de derivá-la do nome.
- **Onde pode ser usada:** métodos de interfaces de repositório.
- **Parâmetros:**
  - `value`: a consulta. Por padrão é **JPQL** (usa nomes de entidade e de campo Java: `Product p`, `p.name`), não
    nomes de tabela;
  - `nativeQuery` (padrão `false`): com `true`, `value` é SQL nativo do banco;
  - `countQuery`: consulta de contagem usada na paginação (`Page<T>`). Útil quando a contagem derivada automática
    seria ineficiente ou impossível (ex.: com `group by`);
  - `countProjection`: projeção da contagem gerada;
  - `name` / `countName`: usar uma *named query*;
  - `queryRewriter`: classe que reescreve a consulta antes de executar.
- **Parâmetros nomeados:** `:id`, `:email` são casados com os nomes dos parâmetros Java (compilação com
  `-parameters`). Sem isso seria preciso `@Param("id")`. Também existe a forma posicional `?1`.
- **No projeto:**
  - `api/modules/user/UserRepository.java` — busca e checagem de existência de e-mail sem diferenciar maiúsculas
    (`lower(u.email) = lower(:email)`);
  - `api/modules/product/ProductRepository.java` — `findWithVariantsById` e `findSummaries`, que usa
    `select new ...ProductSummaryResponse(...)` (*constructor expression*: projeta direto para um DTO), `group by`,
    `like ... escape '!'` e `countQuery` próprio para a paginação;
  - `api/modules/product/ProductVariantRepository.java` — busca de variante pelo produto e checagem de SKUs repetidos;
  - `api/modules/auth/AccessTokenRepository.java` e `api/modules/auth/RefreshTokenRepository.java` — `select`, `update` e
    `delete` (estes dois últimos junto com `@Modifying`).

**Exemplos de variações:**

```java
// JPQL com parâmetro nomeado (o padrão do projeto). Usa ENTIDADE e CAMPO Java.
@Query("select u from User u where lower(u.email) = lower(:email)")
Optional<User> findByEmailIgnoreCase(String email);

// @Param: quando o nome Java é diferente do da query (ou sem compilar com -parameters)
@Query("select p from Product p where lower(p.name) like lower(:term)")
List<Product> search(@Param("term") String text);

// Posicional
@Query("select p from Product p where p.id = ?1 and p.name = ?2")
Optional<Product> find(Long id, String name);

// SQL nativo: usa TABELA e COLUNA, e recursos do Postgres
@Query(value = "select * from products where options @> cast(:option as jsonb)", nativeQuery = true)
List<Product> findHavingOption(String option);          // option = "[\"Cor\"]"

// Paginação com countQuery próprio
@Query(
    value = "select p from Product p join p.variants v where v.stock > 0 group by p",
    countQuery = "select count(distinct p) from Product p join p.variants v where v.stock > 0"
)
Page<Product> findInStock(Pageable pageable);
// Sem countQuery, o Spring Data tentaria derivar "select count(p) ... group by p", que conta por grupo.

// Projeção direto para DTO (constructor expression) — nome COMPLETO da classe
@Query("""
    select new noleto.vinicius.a.everything.store.api.modules.product.dto.PriceRange(min(v.price), max(v.price))
    from ProductVariant v where v.product.id = :productId
    """)
PriceRange priceRange(Long productId);   // PriceRange é um record hipotético (BigDecimal min, BigDecimal max)

// Busca com LIKE e escape (a ideia do findSummaries): o usuário digita "50%" e o % deve ser literal
@Query("select p from Product p where lower(p.name) like :pattern escape '!'")
List<Product> searchByName(String pattern);   // pattern = "%50!%%" → nomes que contêm "50%"
```

### `@Modifying` — `org.springframework.data.jpa.repository`

- **O que faz:** indica que a `@Query` é de **escrita** (`update`/`delete`/`insert` em JPQL ou SQL). Sem ela, o
  Spring Data tenta executar como consulta e falha. O retorno pode ser `void` ou `int`/`Integer` (linhas afetadas).
  Precisa rodar dentro de uma transação.
- **Onde pode ser usada:** métodos de repositório com `@Query`.
- **Parâmetros:**
  - `flushAutomatically` (padrão `false`): faz flush das mudanças pendentes antes de executar;
  - `clearAutomatically` (padrão `false`): limpa o contexto de persistência depois, para não ficar com entidades
    desatualizadas em memória (o `update` em massa não atualiza objetos já carregados).
- **No projeto:** 4 métodos em `AccessTokenRepository` (delete por hash, por família, por usuário e vencidos) e
  4 em `RefreshTokenRepository` (delete por hash, revogação da família via `update`, delete por usuário e vencidos).
  `deleteExpired` retorna `int`, usado no log do `PruneExpiredTokens`.

**Exemplos de variações:**

```java
// delete com retorno de linhas afetadas (o do projeto)
@Modifying
@Query("delete from RefreshToken t where t.expiresAt <= :now")
int deleteExpired(Instant now);

// update em massa (o do projeto)
@Modifying
@Query("update RefreshToken t set t.revoked = true where t.familyId = :familyId")
int revokeFamily(UUID familyId);

// clearAutomatically: evita ler valor velho depois do update
@Modifying(clearAutomatically = true)
@Query("update ProductVariant v set v.stock = 0 where v.product.id = :productId")
void zeroStock(Long productId);

// flushAutomatically: manda alterações pendentes ANTES do update em massa
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("delete from ProductVariant v where v.stock = 0")
void deleteOutOfStock();
```

O problema que `clearAutomatically` resolve:

```java
@Transactional
public void example(Long productId) {
    ProductVariant v = variants.findById(1L).orElseThrow();  // stock = 10, fica no contexto de persistência
    variants.zeroStock(productId);                           // no banco: stock = 0
    v.getStock();                                            // sem clear: ainda 10 (objeto em memória)
    variants.findById(1L).get().getStock();                  // sem clear: 10 de novo (vem do cache da sessão)
}
```

E o que `flushAutomatically` resolve:

```java
v.setStock(0);              // alteração só em memória (dirty checking grava no commit)
variants.deleteOutOfStock();// sem flush antes: o banco ainda vê stock = 10 e não apaga essa variante
```

### `@Lock` — `org.springframework.data.jpa.repository`

- **O que faz:** aplica um lock JPA na consulta.
- **Onde pode ser usada:** métodos de repositório.
- **Parâmetro:** `value` — um `jakarta.persistence.LockModeType`:
  - `PESSIMISTIC_WRITE`: `SELECT ... FOR UPDATE`; outras transações que tentem travar a mesma linha esperam;
  - `PESSIMISTIC_READ`: lock compartilhado (`FOR SHARE` no Postgres);
  - `PESSIMISTIC_FORCE_INCREMENT`: lock pessimista + incrementa `@Version`;
  - `OPTIMISTIC` / `OPTIMISTIC_FORCE_INCREMENT`: checagem por `@Version` no commit;
  - `NONE`.
- **No projeto:** `api/modules/auth/RefreshTokenRepository.java` — `@Lock(LockModeType.PESSIMISTIC_WRITE)` na busca do
  refresh token por hash. Garante que duas requisições de refresh simultâneas com o mesmo token não sejam ambas
  aceitas (a segunda espera a primeira terminar e vê o token já usado). Conflitos de lock caem no handler de
  `PessimisticLockingFailureException`.

**Exemplos de variações:**

```java
// PESSIMISTIC_WRITE (o do projeto) → SELECT ... FOR UPDATE
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select t from RefreshToken t where t.tokenHash = :tokenHash")
Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

// Linha do tempo de duas requisições de refresh com o mesmo token:
// T1: SELECT ... FOR UPDATE  → trava a linha, revoga o token (existing.revoke()), emite o par novo
// T2: SELECT ... FOR UPDATE  → ESPERA o commit de T1
// T1: COMMIT
// T2: recebe a linha já atualizada → isRevoked() → trata como reuso: revoga a família inteira e recusa

// PESSIMISTIC_READ → SELECT ... FOR SHARE: outros também leem com FOR SHARE, ninguém altera
@Lock(LockModeType.PESSIMISTIC_READ)
Optional<ProductVariant> findBySku(String sku);

// Com limite de espera pelo lock (em ms); estourou → exceção em vez de esperar para sempre
@Lock(LockModeType.PESSIMISTIC_WRITE)
@QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
Optional<ProductVariant> findWithLockById(Long id);
```

```java
// OPTIMISTIC: não trava nada; detecta conflito no commit. Precisa de @Version na entidade.
@Entity
public class ProductVariant {
    @Version
    private Long version;   // o Hibernate faz: UPDATE ... SET stock=?, version=4 WHERE id=? AND version=3
}

// T1 e T2 leem a variante com version = 3 e stock = 5
// T1: stock = 4 → UPDATE ... WHERE version = 3 → ok, version vira 4
// T2: stock = 4 → UPDATE ... WHERE version = 3 → 0 linhas → ObjectOptimisticLockingFailureException
// Resultado: em vez de "vender" o mesmo item duas vezes, a segunda falha e pode tentar de novo.
```

### `@EntityGraph` — `org.springframework.data.jpa.repository`

- **O que faz:** diz quais relacionamentos carregar **na mesma consulta** (via `join fetch`), mesmo que estejam
  mapeados como `LAZY`. Evita o problema N+1 e o `LazyInitializationException`.
- **Onde pode ser usada:** métodos de repositório (derivados ou com `@Query`).
- **Parâmetros:**
  - `attributePaths`: caminhos a carregar (`"variants"`, `"variants.algo"`);
  - `value`: nome de um `@NamedEntityGraph` declarado na entidade;
  - `type`: `FETCH` (padrão — os atributos listados viram EAGER e o resto LAZY) ou `LOAD` (os listados viram EAGER
    e o resto segue o mapeamento).
- **No projeto:** `api/modules/product/ProductRepository.java` — `@EntityGraph(attributePaths = "variants")` em
  `findWithVariantsById`, para trazer o produto com as variantes em uma consulta.

**Exemplo — o problema e a solução:**

```java
// Sem @EntityGraph: findById + acessar variants = 2 consultas (e N+1 numa lista de produtos)
Product p = products.findById(1L).orElseThrow();   // SELECT * FROM products WHERE id = 1
p.getVariants().size();                            // SELECT * FROM product_variants WHERE product_id = 1
// Fora de transação, essa segunda linha lança LazyInitializationException.

// Com @EntityGraph: 1 consulta com LEFT JOIN
@EntityGraph(attributePaths = "variants")
Optional<Product> findWithVariantsById(Long id);
```

**Exemplos de variações:**

```java
// Vários atributos e caminhos aninhados (hipotéticos)
@EntityGraph(attributePaths = {"variants", "category", "category.parent"})
Optional<Product> findDetailedById(Long id);

// Grafo nomeado declarado na entidade e reaproveitado em vários métodos
@Entity
@NamedEntityGraph(name = "Product.withVariants", attributeNodes = @NamedAttributeNode("variants"))
public class Product { ... }

@EntityGraph("Product.withVariants")
List<Product> findByNameContainingIgnoreCase(String term);

// type = LOAD: os listados viram EAGER, os demais seguem o mapeamento (FETCH força o resto a LAZY)
@EntityGraph(attributePaths = "variants", type = EntityGraph.EntityGraphType.LOAD)
Optional<Product> findById(Long id);
```

> Cuidado ao combinar com paginação: `@EntityGraph` em coleção + `Page<Product>` faz o Hibernate paginar **em
> memória** (aviso `HHH90003004`). Por isso o projeto lista produtos com uma projeção (`findSummaries`) e só usa o
> grafo na busca por id.

---

## 8. Jakarta Persistence / JPA (mapeamento de entidades)

O schema é criado pelas migrations do Flyway (`src/main/resources/db/`); o Hibernate roda com
`ddl-auto: validate`, ou seja, as anotações abaixo **descrevem** as tabelas existentes e o Hibernate confere se
batem, mas não cria nada.

### `@Entity` — `jakarta.persistence`

- **O que faz:** marca a classe como entidade persistente (cada instância é uma linha). Exige um `@Id` e um
  construtor sem argumentos (pelo menos `protected`).
- **Onde pode ser usada:** classe (não `final`, não record — o Hibernate cria proxies dela).
- **Parâmetros:** `name` — nome da entidade nas consultas JPQL (padrão: nome simples da classe, ex.: `Product`).
- **No projeto:** `User`, `Product`, `ProductVariant`, `AccessToken`, `RefreshToken`.

**Exemplo — `name` muda o nome usado no JPQL, não o da tabela:**

```java
@Entity                      // JPQL: "select p from Product p"
@Table(name = "products")
public class Product { ... }

@Entity(name = "Item")       // JPQL passa a ser "select i from Item i"; "from Product" deixa de existir
@Table(name = "products")    // a tabela continua "products"
public class Product { ... }
```

### `@Table` — `jakarta.persistence`

- **O que faz:** define a tabela da entidade (por padrão o nome viria da classe).
- **Onde pode ser usada:** classe de entidade.
- **Parâmetros:** `name`, `schema`, `catalog`, `uniqueConstraints` (`@UniqueConstraint`), `indexes` (`@Index`),
  `check`, `comment`, `options` (os quatro últimos só têm efeito na geração de DDL).
- **No projeto:** `@Table(name = "users")`, `"products"`, `"product_variants"`, `"access_tokens"`,
  `"refresh_tokens"`.

**Exemplo com os outros parâmetros:**

```java
@Entity
@Table(
    name = "product_variants",
    schema = "catalog",                                                      // catalog.product_variants
    uniqueConstraints = @UniqueConstraint(name = "uk_variant_sku", columnNames = "sku"),
    indexes = {
        @Index(name = "idx_variant_product", columnList = "product_id"),
        @Index(name = "idx_variant_price", columnList = "price DESC")
    }
)
public class ProductVariant { ... }
// Com Flyway + ddl-auto: validate, constraints e índices são criados nas migrations;
// aqui serviriam só como documentação.
```

### `@Id` — `jakarta.persistence`

- **O que faz:** marca a chave primária. Sua posição (campo vs. getter) define se o Hibernate acessa o estado por
  campo ou por propriedade — aqui, por campo.
- **Onde pode ser usada:** campo ou getter.
- **Parâmetros:** nenhum. Chaves compostas usam `@IdClass` ou `@EmbeddedId`.
- **No projeto:** campo `Long id` de todas as entidades.

**Exemplos de chave composta** (tabela hipotética `order_items` com PK `(order_id, line)`):

```java
// Opção 1: @EmbeddedId — a chave é um objeto
@Embeddable
public record OrderItemId(Long orderId, Integer line) implements Serializable {}

@Entity
public class OrderItem {
    @EmbeddedId
    private OrderItemId id;          // item.getId().orderId()
}

// Opção 2: @IdClass — os campos ficam "soltos" na entidade
@Entity
@IdClass(OrderItemId.class)
public class OrderItem {
    @Id private Long orderId;        // item.getOrderId()
    @Id private Integer line;
}
// Busca nos dois casos: repository.findById(new OrderItemId(10L, 1))
```

### `@GeneratedValue` — `jakarta.persistence`

- **O que faz:** diz que o valor do `@Id` é gerado automaticamente.
- **Onde pode ser usada:** junto do `@Id`.
- **Parâmetros:**
  - `strategy`:
    | `GenerationType` | Como gera |
    |---|---|
    | `IDENTITY` | coluna auto-incremento/identity do banco; o id só existe após o `INSERT` (impede *batch insert*) |
    | `SEQUENCE` | sequence do banco (configurável com `@SequenceGenerator`); permite batch |
    | `TABLE` | tabela auxiliar de contadores (lenta, rara) |
    | `UUID` | gera `UUID` |
    | `AUTO` (padrão) | o provedor escolhe |
  - `generator`: nome de um gerador declarado (`@SequenceGenerator`, `@TableGenerator`).
- **No projeto:** `@GeneratedValue(strategy = GenerationType.IDENTITY)` em todas as entidades.

**Exemplos de cada estratégia:**

```java
// IDENTITY (o do projeto): coluna GENERATED ... AS IDENTITY / BIGSERIAL no Postgres
@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;
// product.getId() == null até o save(); o INSERT é feito na hora para descobrir o id

// SEQUENCE: o Hibernate pede ids à sequence, em lotes
@Id
@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_seq")
@SequenceGenerator(name = "product_seq", sequenceName = "products_id_seq", allocationSize = 50)
private Long id;
// Reserva 50 ids por ida ao banco → permite batch insert. O allocationSize precisa bater com o
// INCREMENT BY da sequence (CREATE SEQUENCE products_id_seq INCREMENT BY 50).

// UUID: gerado na JVM, existe antes do INSERT
@Id
@GeneratedValue(strategy = GenerationType.UUID)
private UUID id;   // ex.: 3f2b8c1e-...; bom para ids públicos não sequenciais
```

### `@Column` — `jakarta.persistence`

- **O que faz:** configura a coluna de um campo. Sem ela, todo campo não transitório é mapeado assim mesmo, com o
  nome derivado do campo (o Spring Boot converte `camelCase` para `snake_case`, então `@Column(name = ...)` aqui é
  mais documentação/garantia do que necessidade).
- **Onde pode ser usada:** campos ou getters de entidade/embutível.
- **Parâmetros:**
  - `name`: nome da coluna;
  - `nullable` (padrão `true`): só afeta DDL/validação de schema; **não** é validação de entrada;
  - `unique` (padrão `false`);
  - `insertable` / `updatable` (padrão `true`): se o campo entra em `INSERT`/`UPDATE`;
  - `length` (padrão 255): tamanho de `VARCHAR`;
  - `precision` / `scale`: dígitos totais e casas decimais de `NUMERIC`/`DECIMAL`;
  - `columnDefinition`: trecho de DDL literal com o tipo (ex.: `"jsonb"`);
  - `table`, `options`, `comment`, `check`, `secondPrecision`.
- **No projeto (variações usadas):**
  - `@Column(nullable = false)` — campos obrigatórios (`User.name`, `User.email`, `User.password`, `Product.name`, ...);
  - `@Column(name = "user_id", nullable = false)`, `"token_hash"` com `length = 64` (hash SHA-256 em hex),
    `"family_id"`, `"expires_at"` — tokens;
  - `@Column(name = "is_admin", nullable = false)` — `User.admin`;
  - `@Column(nullable = false, length = 64)` — `ProductVariant.sku`;
  - `@Column(nullable = false, precision = 12, scale = 2)` — `ProductVariant.price` (`NUMERIC(12,2)`);
  - `@Column(nullable = false, columnDefinition = "jsonb")` — `Product.options` e `ProductVariant.attributes`;
  - `@Column(name = "created_at", nullable = false, updatable = false)` — data de criação nunca é reescrita;
  - `@Column(name = "updated_at", nullable = false)`.

**Exemplos de outras variações:**

```java
// insertable/updatable = false: campo só de leitura para o Hibernate
@Column(name = "search_rank", insertable = false, updatable = false)
private Integer searchRank;          // preenchido pelo banco (default, trigger, coluna gerada)

// Ler a FK crua sem carregar a entidade relacionada (convive com o @ManyToOne da mesma coluna)
@Column(name = "product_id", insertable = false, updatable = false)
private Long productId;              // variant.getProductId() sem SELECT em products

// unique (só DDL)
@Column(nullable = false, unique = true)
private String email;

// precision/scale vs. tipos
@Column(precision = 12, scale = 2)   // NUMERIC(12,2): até 9.999.999.999,99
private BigDecimal price;
```

`nullable = false` não valida nada no Java: `product.setName(null)` só falha quando o `INSERT`/`UPDATE` chega no
banco (violação de `NOT NULL` → `DataIntegrityViolationException` → 409 aqui). A validação de entrada é papel do
`@NotBlank` no DTO.

### `@OneToMany` — `jakarta.persistence`

- **O que faz:** relacionamento um-para-muitos (um produto tem várias variantes), mapeado como coleção.
- **Onde pode ser usada:** campo/getter do tipo coleção (`List`, `Set`, `Map`).
- **Parâmetros:**
  - `mappedBy`: nome do campo do **outro lado** (`ProductVariant.product`) que é o dono da relação (onde está a
    FK). Com `mappedBy`, este lado é só o "espelho": quem grava a FK é o `@ManyToOne`;
  - `cascade`: operações propagadas para os filhos (`PERSIST`, `MERGE`, `REMOVE`, `REFRESH`, `DETACH`, ou `ALL`);
  - `orphanRemoval` (padrão `false`): com `true`, tirar um filho da coleção faz `DELETE` dele;
  - `fetch` (padrão `LAZY` para coleções);
  - `targetEntity`: tipo do filho, quando a coleção não é genérica.
- **No projeto:** `api/modules/product/Product.java` —
  `@OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)` em `variants`. Salvar o
  produto salva as variantes; remover uma variante da lista a apaga; apagar o produto apaga as variantes.

**Exemplo — o que cada parte da configuração do projeto faz:**

```java
@OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
@OrderBy("id")
private List<ProductVariant> variants = new ArrayList<>();

// cascade PERSIST: um save só grava produto e variantes
Product p = new Product("Camiseta", null, List.of("Cor"));
p.addVariant(variantAzul);          // addVariant liga os dois lados: variant.setProduct(this)
products.save(p);                   // INSERT products + INSERT product_variants

// orphanRemoval: tirar da lista = apagar
p.removeVariant(variantAzul);       // no commit: DELETE FROM product_variants WHERE id = ?

// cascade REMOVE: apagar o pai apaga os filhos antes
products.delete(p);                 // DELETE das variantes, depois DELETE do produto
```

**Exemplos de variações:**

```java
// Cascade parcial: salva junto, mas não apaga junto
@OneToMany(mappedBy = "product", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
private List<ProductVariant> variants;
// products.delete(p) com variantes existentes → violação de FK

// Sem cascade: cada filho é salvo pelo próprio repositório
@OneToMany(mappedBy = "product")
private List<ProductVariant> variants;
// products.save(p); variantsRepository.saveAll(p.getVariants());

// Unidirecional: sem campo "product" na variante; o lado Product controla a FK
@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
@JoinColumn(name = "product_id")
private List<ProductVariant> variants;

// Set em vez de List (evita duplicados; exige equals/hashCode bem feitos na entidade filha)
@OneToMany(mappedBy = "product")
private Set<ProductVariant> variants = new HashSet<>();
```

> Com `mappedBy`, **só o lado `@ManyToOne` grava a FK**. Fazer `p.getVariants().add(v)` sem
> `v.setProduct(p)` não liga nada no banco — por isso o projeto expõe `addVariant`, que faz os dois.

### `@ManyToOne` — `jakarta.persistence`

- **O que faz:** relacionamento muitos-para-um (várias variantes pertencem a um produto). É o lado dono da FK.
- **Onde pode ser usada:** campo/getter cujo tipo é outra entidade.
- **Parâmetros:**
  - `fetch` (padrão **`EAGER`** — recomenda-se trocar para `LAZY`, como aqui);
  - `optional` (padrão `true`): com `false`, a relação é obrigatória (permite `inner join` e otimizações);
  - `cascade`, `targetEntity`.
- **No projeto:** `api/modules/product/ProductVariant.java` — `@ManyToOne(fetch = FetchType.LAZY, optional = false)` em
  `product`.

**Exemplo — `LAZY` vs. `EAGER` no código:**

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)   // o do projeto
@JoinColumn(name = "product_id", nullable = false)
private Product product;

ProductVariant v = variants.findById(7L).orElseThrow();   // SELECT só em product_variants
v.getProduct();              // devolve um PROXY, sem consulta
v.getProduct().getId();      // o id já é conhecido pela FK: normalmente sem consulta
v.getProduct().getName();    // agora sim: SELECT em products (precisa de transação aberta)

@ManyToOne                   // padrão EAGER
private Product product;
// Todo SELECT de variante já busca o produto junto. Numa lista de 100 variantes, pode virar
// 1 consulta + até 100 consultas extras (N+1) quando vem de JPQL.
```

**Variação usada nos tokens:** `AccessToken` e `RefreshToken` **não** usam `@ManyToOne User user`; guardam só
`@Column(name = "user_id") Long userId`. É uma escolha válida quando você nunca precisa navegar para a entidade:
evita proxies e consultas, e o `delete from AccessToken t where t.userId = :userId` fica direto.

### `@JoinColumn` — `jakarta.persistence`

- **O que faz:** configura a coluna de chave estrangeira de um relacionamento (padrão seria
  `<campo>_<id da outra tabela>`, ex.: `product_id`).
- **Onde pode ser usada:** junto de `@ManyToOne`, `@OneToOne` (e `@OneToMany` unidirecional).
- **Parâmetros:** `name`, `referencedColumnName`, `nullable`, `unique`, `insertable`, `updatable`,
  `columnDefinition`, `foreignKey` (`@ForeignKey`), `table`, `options`, `comment`.
- **No projeto:** `@JoinColumn(name = "product_id", nullable = false)` em `ProductVariant.product`.

**Exemplos de variações:**

```java
@JoinColumn(name = "product_id", nullable = false)                          // o do projeto

@JoinColumn(name = "product_id",
            foreignKey = @ForeignKey(name = "fk_variant_product"))         // nome da FK (só DDL)

@JoinColumn(name = "product_sku", referencedColumnName = "sku")             // FK para coluna que não é a PK

@JoinColumn(name = "product_id", insertable = false, updatable = false)     // relação só de leitura
// (usado quando outro campo, ex. Long productId, é quem grava a coluna)
```

### `@OrderBy` — `jakarta.persistence`

- **O que faz:** define a ordem em que a coleção é carregada do banco (vira `ORDER BY` no SQL).
- **Onde pode ser usada:** campos de coleção de relacionamento (`@OneToMany`, `@ManyToMany`, `@ElementCollection`).
- **Parâmetros:** `value` — lista de campos da entidade filha com `ASC`/`DESC` (ex.: `"price DESC, id"`). Vazio =
  ordena pela chave primária.
- **Não confundir** com `org.hibernate.annotations.SQLOrder` (SQL puro) nem com `@OrderColumn` (persiste a posição).
- **No projeto:** `@OrderBy("id")` em `Product.variants` — variantes sempre na ordem de criação.

**Exemplos de variações e das alternativas:**

```java
@OrderBy("id")                 // o do projeto → ORDER BY id ASC
@OrderBy                       // vazio → pela PK (mesmo efeito aqui)
@OrderBy("price DESC")         // mais cara primeiro
@OrderBy("price DESC, sku")    // empate no preço → por SKU (campos Java, não colunas)

// org.hibernate.annotations.SQLOrder: SQL puro, permite funções e nomes de coluna
@SQLOrder("lower(sku) asc")
private List<ProductVariant> variants;

// @OrderColumn: a ordem da lista é GRAVADA numa coluna (precisa existir na tabela)
@OneToMany(mappedBy = "product")
@OrderColumn(name = "position")
private List<ProductVariant> variants;
// Collections.swap(variants, 0, 1) → no commit atualiza "position" das duas linhas
```

---

## 9. Hibernate (extensões do JPA)

### `@CreationTimestamp` — `org.hibernate.annotations`

- **O que faz:** preenche o campo com o instante atual **no `INSERT`**.
- **Onde pode ser usada:** campos de data/hora (`Instant`, `LocalDateTime`, `OffsetDateTime`, `Date`...).
- **Parâmetros:** `source` — `SourceType.VM` (padrão; hora da JVM) ou `SourceType.DB` (hora do banco). Nas versões
  recentes, `@CurrentTimestamp(event = INSERT)` é a forma genérica equivalente.
- **No projeto:** `createdAt` de todas as entidades, sempre com `@Column(updatable = false)`.

### `@UpdateTimestamp` — `org.hibernate.annotations`

- **O que faz:** preenche o campo com o instante atual no `INSERT` **e em todo `UPDATE`** da entidade.
- **Onde pode ser usada:** campos de data/hora.
- **Parâmetros:** `source` (igual ao anterior).
- **Observação:** só é acionado quando o Hibernate grava a entidade; um `update` em massa via `@Query`/`@Modifying`
  não o atualiza.
- **No projeto:** `updatedAt` de `User`, `Product` e `ProductVariant`.

**Exemplos das duas anotações e de suas variações:**

```java
// O par do projeto
@CreationTimestamp
@Column(name = "created_at", nullable = false, updatable = false)
private Instant createdAt;     // preenchido no INSERT; o updatable = false impede reescrita

@UpdateTimestamp
@Column(name = "updated_at", nullable = false)
private Instant updatedAt;     // preenchido no INSERT e em todo UPDATE

// source = DB: usa a hora do banco (um relógio só, mesmo com várias instâncias da API)
@CreationTimestamp(source = SourceType.DB)
private Instant createdAt;

// Forma genérica equivalente (Hibernate 6.2+)
@CurrentTimestamp(event = EventType.INSERT)                       // = @CreationTimestamp
@CurrentTimestamp(event = {EventType.INSERT, EventType.UPDATE})   // = @UpdateTimestamp
```

Quando o `@UpdateTimestamp` **não** atualiza:

```java
// 1. Nada mudou: sem campo alterado não há UPDATE, logo updated_at fica igual
product.setName(product.getName());

// 2. Update em massa via @Query: o Hibernate não passa pela entidade
@Modifying
@Query("update Product p set p.name = :name where p.id = :id")
void rename(Long id, String name);                  // updated_at fica velho

@Modifying
@Query("update Product p set p.name = :name, p.updatedAt = CURRENT_TIMESTAMP where p.id = :id")
void rename(Long id, String name);                  // correção: atualize na própria query
```

### `@JdbcTypeCode` — `org.hibernate.annotations`

- **O que faz:** diz ao Hibernate qual tipo JDBC/SQL usar para o campo. Com `SqlTypes.JSON`, o Hibernate serializa o
  objeto Java (lista, mapa, record...) para JSON ao gravar e desserializa ao ler, usando o Jackson.
- **Onde pode ser usada:** campos/getters de entidades e embutíveis.
- **Parâmetro:** `value` — um código de `org.hibernate.type.SqlTypes` (`JSON`, `ARRAY`, `UUID`, `INET`, `VARCHAR`...).
- **No projeto:** `@JdbcTypeCode(SqlTypes.JSON)` com `@Column(columnDefinition = "jsonb")` em
  `Product.options` (`List<String>`, ex.: `["Cor", "Tamanho"]`) e `ProductVariant.attributes`
  (`Map<String, String>`, ex.: `{"Cor": "Azul", "Tamanho": "M"}`), gravados em colunas `jsonb` do Postgres.

**Exemplos de variações:**

```java
// Lista → array JSON (o do projeto)
@JdbcTypeCode(SqlTypes.JSON)
@Column(nullable = false, columnDefinition = "jsonb")
private List<String> options;                  // grava ["Cor", "Tamanho"]

// Mapa → objeto JSON (o do projeto)
@JdbcTypeCode(SqlTypes.JSON)
@Column(nullable = false, columnDefinition = "jsonb")
private Map<String, String> attributes;        // grava {"Cor": "Azul", "Tamanho": "M"}

// Record → objeto JSON (hipotético)
public record Dimensions(int widthCm, int heightCm, int depthCm) {}

@JdbcTypeCode(SqlTypes.JSON)
@Column(columnDefinition = "jsonb")
private Dimensions dimensions;                 // grava {"widthCm": 30, "heightCm": 20, "depthCm": 5}

// Array nativo do Postgres em vez de JSON
@JdbcTypeCode(SqlTypes.ARRAY)
@Column(columnDefinition = "text[]")
private List<String> tags;                     // grava {promo,verao}

// Outros tipos específicos
@JdbcTypeCode(SqlTypes.INET)
private InetAddress lastLoginIp;               // coluna inet
```

> Um campo JSON é tratado como **um valor só**: alterar um item com `attributes.put(...)` em uma lista/mapa
> carregado funciona (o Hibernate compara o valor inteiro no flush), mas não há como consultar por JPQL "dentro"
> do JSON — para isso use `@Query(nativeQuery = true)` com operadores do Postgres (`->>`, `@>`).

---

## 10. Jakarta Bean Validation

Validam os **dados de entrada** (os DTOs/records em `api/*/dto/`). As restrições só são verificadas quando algo
dispara a validação — aqui, o `@Valid` nos parâmetros `@RequestBody` dos controllers. Quando falham, o Spring lança
`MethodArgumentNotValidException`, que o `GlobalExceptionHandler` transforma em **422** com o erro de cada campo.

**Parâmetros comuns a todas as restrições:**
- `message`: mensagem de erro (texto ou chave `{...}` de um arquivo de mensagens);
- `groups`: grupos de validação (validar só parte das regras em certos fluxos, com `@Validated(Grupo.class)`);
- `payload`: metadados extras para clientes da API de validação.

**Exemplos de `message`:**

```java
@NotBlank                                         // mensagem padrão do Hibernate Validator ("must not be blank"
String name;                                      // ou a traduzida, conforme o Locale)

@NotBlank(message = "O nome é obrigatório.")      // texto fixo
String name;

@Size(min = 8, max = 72, message = "A senha deve ter entre {min} e {max} caracteres.")
String password;                                  // {min} e {max} são trocados por 8 e 72

@NotBlank(message = "{product.name.required}")    // chave em src/main/resources/ValidationMessages.properties
String name;
```

**Exemplo de `groups`** — regras diferentes para criar e atualizar com o mesmo DTO:

```java
public interface OnCreate {}
public interface OnUpdate {}

public record ProductRequest(
    @Null(groups = OnCreate.class)            // no create, o id não pode vir
    @NotNull(groups = OnUpdate.class)         // no update, o id é obrigatório
    Long id,

    @NotBlank String name                     // sem groups = grupo Default
) {}

@PostMapping
public ProductResponse store(@Validated(OnCreate.class) @RequestBody ProductRequest request) { ... }

@PutMapping
public ProductResponse update(@Validated(OnUpdate.class) @RequestBody ProductRequest request) { ... }
```

> Armadilha: `@Validated(OnCreate.class)` roda **só** as regras de `OnCreate`; o `@NotBlank name` (grupo
> `Default`) é ignorado. Para incluí-lo: `@Validated({OnCreate.class, Default.class})`, ou declare
> `interface OnCreate extends Default {}`.

**Onde podem ser usadas:** campos, getters, parâmetros, **componentes de record** (como aqui) e, por serem
`TYPE_USE`, também **dentro de genéricos**: `List<@NotBlank String>`.

> Sobre `null`: exceto `@NotNull`, `@NotBlank` e `@NotEmpty`, as restrições **consideram `null` válido**. Por isso
> `@Size(max = 5000) String description` aceita descrição ausente; para obrigar, combine com `@NotNull`/`@NotBlank`.

### `@Valid` — `jakarta.validation`

- **O que faz:** dispara a validação **em cascata** do objeto anotado: valida suas restrições e as dos objetos
  aninhados que também tenham `@Valid`.
- **Onde pode ser usada:** parâmetros, campos, componentes de record, retornos e argumentos de tipo
  (`List<@Valid VariantRequest>`).
- **Parâmetros:** nenhum.
- **Variação do Spring:** `@Validated` (`org.springframework.validation.annotation`) faz o mesmo em parâmetros, mas
  aceita **grupos**; na classe, ativa validação de parâmetros de métodos de qualquer bean.
- **No projeto:**
  - em todos os `@RequestBody` dos controllers (`@Valid @RequestBody CreateProductRequest request`);
  - em `CreateProductRequest`: `List<@Valid VariantRequest> variants` — sem esse `@Valid`, as variantes da lista
    não seriam validadas.

**Exemplo — o efeito da cascata:**

```java
public record CreateProductRequest(
    @NotBlank @Size(max = 255) String name,
    ...
    @NotEmpty @Size(max = 200) List<@Valid VariantRequest> variants
) {}

// POST /api/products
// {"name": "Camiseta", "variants": [{"sku": "", "price": -1, "stock": 3}]}
//
// Com o @Valid dentro da lista → 422 com erros em variants[0].sku e variants[0].price
// Sem ele                       → passa! Só "variants não vazia" é checado; a variante inválida
//                                 só seria barrada no banco (ou nem isso).
```

**Exemplos de variações:**

```java
// Objeto aninhado: @Valid no campo
public record CreateOrderRequest(
    @Valid @NotNull AddressRequest shippingAddress,   // valida as regras de dentro de AddressRequest
    @NotEmpty List<@Valid OrderItemRequest> items
) {}

// @Valid vs. @Validated no parâmetro
public ProductResponse store(@Valid @RequestBody CreateProductRequest r)                    // grupo Default
public ProductResponse store(@Validated(OnCreate.class) @RequestBody CreateProductRequest r)// grupo escolhido

// @Validated na CLASSE de um bean qualquer: valida parâmetros e retorno dos métodos
@Validated
@Component
public class ListProducts {
    public PageResponse<ProductSummaryResponse> handle(String search, @Min(1) int page, @Min(1) @Max(100) int size) { ... }
}
// listProducts.handle(null, 0, 20) → ConstraintViolationException (page deve ser ≥ 1)

// Em controllers (Spring 6.1+), restrições direto em @RequestParam/@PathVariable já são validadas,
// sem @Validated na classe:
@GetMapping
public PageResponse<ProductSummaryResponse> index(@RequestParam(defaultValue = "1") @Min(1) int page, ...)
// GET /api/products?page=0 → HandlerMethodValidationException → 422 {"errors": {"page": "..."}}
// (o GlobalExceptionHandler usa o nome que o cliente vê: com @RequestParam("p"), a chave é "p").
```

### `@NotNull`

- **O que faz:** o valor não pode ser `null` (mas pode ser vazio).
- **Aplica-se a:** qualquer tipo.
- **No projeto:** `VariantRequest` — `@NotNull ... BigDecimal price`, `@NotNull @Min(0) Integer stock`.

### `@NotBlank`

- **O que faz:** a string não pode ser `null`, vazia nem só espaços.
- **Aplica-se a:** `CharSequence` (`String`).
- **No projeto:** nomes, e-mails, senhas, SKU, `refreshToken`, `currentPassword` e cada item de `options`
  (`List<@NotBlank @Size(max = 50) String> options`).

### `@NotEmpty`

- **O que faz:** não pode ser `null` nem vazio (`size() > 0`/`length() > 0`). Diferente de `@NotBlank`, aceita uma
  string só com espaços.
- **Aplica-se a:** `CharSequence`, `Collection`, `Map`, arrays.
- **No projeto:** `CreateProductRequest` — `@NotEmpty @Size(max = 200) List<@Valid VariantRequest> variants`
  (todo produto nasce com ao menos uma variante).

**Comparação das três "não vazio":**

| Valor | `@NotNull` | `@NotEmpty` | `@NotBlank` |
|---|---|---|---|
| `null` | ✗ | ✗ | ✗ |
| `""` | ✓ | ✗ | ✗ |
| `"   "` | ✓ | ✓ | ✗ |
| `"Camiseta"` | ✓ | ✓ | ✓ |
| `List.of()` | ✓ | ✗ | (não se aplica) |
| `List.of(v1)` | ✓ | ✓ | (não se aplica) |

```java
@NotNull  Integer stock;                  // 0 é válido; só null falha
@NotEmpty List<VariantRequest> variants;  // [] falha
@NotBlank String sku;                     // "  " falha
```

### `@Size`

- **O que faz:** o tamanho deve estar entre `min` e `max` (inclusive).
- **Aplica-se a:** `CharSequence` (caracteres), `Collection`/`Map` (elementos), arrays.
- **Parâmetros:** `min` (padrão 0), `max` (padrão `Integer.MAX_VALUE`).
- **No projeto:**
  - `@Size(max = 255)` — nome e e-mail;
  - `@Size(max = 5000)` — descrição do produto;
  - `@Size(min = 8, max = 72)` — senha no cadastro/troca. O `max = 72` não é arbitrário: o **BCrypt só considera
    os primeiros 72 bytes** da senha;
  - `@Size(max = 72)` — senha no login;
  - `@Size(max = 64)` — SKU (igual ao `length` da coluna);
  - `@Size(max = 5)` na lista `options` e `@Size(max = 50)` em cada opção;
  - `@Size(max = 200)` na lista `variants`.

**Exemplos de valores:**

```java
@Size(min = 8, max = 72) String password;
// "1234567"   (7)  → ✗      "12345678" (8) → ✓      null → ✓ (combine com @NotBlank)

@Size(max = 5) List<@NotBlank @Size(max = 50) String> options;
// ["Cor", "Tamanho"]                       → ✓
// ["A", "B", "C", "D", "E", "F"]           → ✗ na lista (6 > 5)
// ["Cor", ""]                              → ✗ em options[1] (@NotBlank do item)

@Size(min = 1, max = 3) Map<String, String> attributes;   // conta pares chave/valor
```

### `@Email`

- **O que faz:** a string deve ter formato de e-mail. A verificação é permissiva (basicamente `algo@algo`); não
  garante que o domínio exista.
- **Aplica-se a:** `CharSequence`.
- **Parâmetros extras:** `regexp` e `flags` para restringir o formato.
- **No projeto:** `RegisterRequest.email` — `@NotBlank @Email @Size(max = 255)`.

**Exemplos de valores e da variação com `regexp`:**

```java
@Email String email;
// "ana@loja.com" → ✓     "ana@loja" → ✓ (permissivo: não exige ponto no domínio)
// "ana.loja.com" → ✗     ""        → ✓ (vazio passa! por isso o @NotBlank junto)

@Email(regexp = ".+@.+\\..+") String email;   // além do formato, exige um ponto depois do @
// "ana@loja" → ✗
```

### `@Min`

- **O que faz:** o número deve ser `>=` ao valor.
- **Aplica-se a:** tipos inteiros, `BigDecimal`, `BigInteger` (e wrappers). Não use com `double`/`float`
  (arredondamento).
- **Parâmetro:** `value` (`long`). O par é `@Max`.
- **No projeto:** `VariantRequest.stock` — `@Min(0)` (estoque não negativo).

**Exemplos:**

```java
@NotNull @Min(0) Integer stock;         // o do projeto
// -1 → ✗     0 → ✓     150 → ✓     null → ✗ (pelo @NotNull; o @Min sozinho aceitaria)

@Min(1) @Max(100) int size;             // faixa fechada: 1..100
```

### `@DecimalMin`

- **O que faz:** como `@Min`, mas o limite é uma `String` decimal, permitindo frações e precisão exata.
- **Aplica-se a:** `BigDecimal`, `BigInteger`, `CharSequence`, tipos inteiros.
- **Parâmetros:** `value` (ex.: `"0.00"`), `inclusive` (padrão `true`; com `false` exige estritamente maior). O par
  é `@DecimalMax`.
- **No projeto:** `VariantRequest.price` — `@DecimalMin("0.00")`.

**Exemplos:**

```java
@DecimalMin("0.00") BigDecimal price;                          // o do projeto: grátis é permitido
// -0.01 → ✗     0.00 → ✓     59.90 → ✓

@DecimalMin(value = "0.00", inclusive = false) BigDecimal price;   // estritamente maior que zero
// 0.00 → ✗     0.01 → ✓

@DecimalMin("0.01") @DecimalMax("99999.99") BigDecimal price;     // faixa com casas decimais
```

### `@Digits`

- **O que faz:** limita a quantidade de dígitos da parte inteira e da fracionária.
- **Aplica-se a:** `BigDecimal`, `BigInteger`, `CharSequence`, tipos inteiros.
- **Parâmetros:** `integer` (máx. de dígitos inteiros), `fraction` (máx. de casas decimais).
- **No projeto:** `VariantRequest.price` — `@Digits(integer = 10, fraction = 2)`, coerente com a coluna
  `NUMERIC(12,2)` (10 + 2 = 12 dígitos). Assim um valor grande demais é recusado com 422 em vez de estourar no banco.

**Exemplos de valores:**

```java
@Digits(integer = 10, fraction = 2) BigDecimal price;
// 59.90          → ✓
// 59.9           → ✓ (1 casa ≤ 2)
// 59.999         → ✗ (3 casas)
// 12345678901.00 → ✗ (11 dígitos inteiros)
// 9999999999.99  → ✓ (o maior valor que cabe em NUMERIC(12,2))
```

**Exemplo — as quatro restrições do preço trabalhando juntas:**

```java
@NotNull                              // tem que vir
@DecimalMin("0.00")                   // não pode ser negativo
@Digits(integer = 10, fraction = 2)   // tem que caber na coluna
BigDecimal price
// {"price": null}   → ✗ @NotNull
// {"price": -5}     → ✗ @DecimalMin
// {"price": 1.999}  → ✗ @Digits
// {"price": 59.9}   → ✓ (e o setPrice da entidade grava 59.90)
```

**Outras restrições da mesma família, não usadas aqui (com exemplos):**

```java
@Null Long id;                             // tem que vir null (ex.: o cliente não escolhe o id no create)
@Max(100) int size;                        // ≤ 100
@DecimalMax("99999.99") BigDecimal price;  // ≤ 99999.99 (inclusive = false → <)
@Positive int quantity;                    // > 0          (0 → ✗)
@PositiveOrZero Integer stock;             // ≥ 0          (mesmo efeito do @Min(0) do projeto)
@Negative BigDecimal discount;             // < 0
@NegativeOrZero BigDecimal adjustment;     // ≤ 0
@Pattern(regexp = "[A-Z0-9-]+") String sku;// a string INTEIRA tem que casar: "CAM-AZ-M" ✓, "cam az" ✗
@Past LocalDate birthDate;                 // antes de agora
@PastOrPresent Instant paidAt;             // antes ou agora
@Future Instant couponExpiresAt;           // depois de agora
@FutureOrPresent LocalDate deliveryDate;   // hoje ou depois
@AssertTrue boolean acceptedTerms;         // precisa ser true
@AssertFalse Boolean blocked;              // precisa ser false
```

**Exemplo — regra entre dois campos com `@AssertTrue` num método:**

```java
public record ChangePasswordRequest(
    @NotBlank String currentPassword,
    @NotBlank @Size(min = 8, max = 72) String newPassword
) {
    @AssertTrue(message = "A nova senha deve ser diferente da atual.")
    public boolean isNewPasswordDifferent() {        // método "isX" é tratado como propriedade
        return newPassword == null || !newPassword.equals(currentPassword);
    }
}
// {"current_password": "segredo123", "new_password": "segredo123"} → 422 no campo "newPasswordDifferent"
```

---

## 11. Lombok

O Lombok é um **processador de anotações**: gera código (getters, construtores, logger) durante a compilação. As
anotações têm retenção `SOURCE` e não existem em tempo de execução. Está configurado como `annotationProcessorPaths`
no `pom.xml`.

### `@Getter` — `lombok`

- **O que faz:** gera `getX()` (ou `isX()` para `boolean` primitivo) para cada campo.
- **Onde pode ser usada:** classe (todos os campos não estáticos) ou campo específico.
- **Parâmetros:** `value` — `AccessLevel` (`PUBLIC` padrão, `PROTECTED`, `PACKAGE`, `PRIVATE`, `NONE` para não
  gerar); `lazy = true` (só em campo `private final`: calcula na primeira chamada e guarda); `onMethod` (copia
  anotações para o método gerado).
- **No projeto:** nas entidades (`User`, `Product`, `ProductVariant`, `AccessToken`, `RefreshToken`) e em
  `ApiException` (gera `getStatus()`, usado pelo `GlobalExceptionHandler`).

**Exemplos de variações (com o código que o Lombok gera):**

```java
@Getter                                   // na classe: um getter por campo
public class Product {
    private Long id;                      // → public Long getId()
    private String name;                  // → public String getName()
}

@Getter private boolean admin;            // boolean primitivo → public boolean isAdmin()
@Getter private Boolean active;           // wrapper           → public Boolean getActive()

@Getter(AccessLevel.PROTECTED)
private String password;                  // → protected String getPassword()

@Getter                                   // classe com @Getter...
public class User {
    @Getter(AccessLevel.NONE)
    private String internalNote;          // ...mas este campo fica SEM getter
}

@Getter(lazy = true)
private final BigDecimal stockValue = calculateStockValue();
// → calcula só na primeira chamada de getStockValue() e guarda o resultado (thread-safe)

@Getter(onMethod_ = @JsonIgnore)
private String password;                  // → @JsonIgnore public String getPassword()
```

### `@Setter` — `lombok`

- **O que faz:** gera `setX(valor)` para campos não `final`.
- **Onde pode ser usada:** classe ou campo. A anotação no campo **sobrepõe** a da classe.
- **Parâmetros:** `value` (`AccessLevel`), `onMethod`, `onParam`.
- **Se já existir um método com o mesmo nome, o Lombok não gera** — é o caso de `ProductVariant.setPrice`, escrito
  à mão para fixar 2 casas decimais.
- **No projeto:**
  - `@Setter` na classe de `User`, `Product`, `ProductVariant`;
  - `@Setter(AccessLevel.NONE)` em campos que não devem ter setter público: `User.admin` (ninguém vira admin por
    setter), `Product.options` (imutável após a criação) e `Product.variants` (a lista é gerenciada por métodos
    próprios);
  - `@Setter(AccessLevel.PACKAGE)` em `ProductVariant.product` — só classes do pacote `product` podem ligar a
    variante a um produto (mantém os dois lados da relação consistentes).
  - `AccessToken` e `RefreshToken` não têm `@Setter`: são praticamente imutáveis.

**Exemplo — as combinações usadas no `Product` e no `ProductVariant`:**

```java
@Setter                                       // classe: setter público para todos...
public class Product {
    private String name;                      // → public void setName(String name)

    @Setter(AccessLevel.NONE)                 // ...exceto este: nenhum setter
    private List<String> options;

    @Setter(AccessLevel.NONE)
    private List<ProductVariant> variants;    // mexe-se só via addVariant/removeVariant
}

@Setter
public class ProductVariant {
    @Setter(AccessLevel.PACKAGE)              // → void setProduct(Product p)  (sem "public")
    private Product product;                  // só o pacote product (ex.: Product.addVariant) chama

    private BigDecimal price;
    // Setter escrito à mão: o Lombok vê que já existe setPrice e NÃO gera outro
    public void setPrice(BigDecimal price) {
        this.price = price.setScale(2, RoundingMode.HALF_UP);   // 59.9 → 59.90
    }
}
```

**Outras variações:**

```java
@Setter(AccessLevel.PROTECTED) private String slug;   // → protected void setSlug(String slug)
@Setter(onParam_ = @NonNull) private String name;     // → public void setName(@NonNull String name)
@Setter(onMethod_ = @Deprecated) private String code; // → @Deprecated public void setCode(String code)
```

### `@NoArgsConstructor` — `lombok`

- **O que faz:** gera um construtor sem argumentos.
- **Onde pode ser usada:** classe.
- **Parâmetros:** `access` (`AccessLevel`, padrão `PUBLIC`), `force = true` (inicializa campos `final` com
  `0`/`null`/`false`), `staticName` (gera um método fábrica estático no lugar), `onConstructor`.
- **Por que nas entidades:** o JPA exige construtor sem argumentos para instanciar a entidade ao ler do banco. Seria
  possível restringir com `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, que o JPA também aceita.
- **No projeto:** `User`, `Product`, `ProductVariant`, `AccessToken`, `RefreshToken`.

**Exemplos de variações (com o código gerado):**

```java
@NoArgsConstructor                                  // → public Product() {}          (o do projeto)
@NoArgsConstructor(access = AccessLevel.PROTECTED)  // → protected Product() {}
// O JPA aceita protected, e o resto do código fica obrigado a usar o construtor com argumentos
// new Product(name, description, options) — que garante um produto válido.

@NoArgsConstructor(force = true)                    // campos final recebem 0 / null / false
public class Money {
    private final BigDecimal amount;                // → this.amount = null
    private final int scale;                        // → this.scale = 0
}

@NoArgsConstructor(staticName = "empty")            // → private Cart() {} + public static Cart empty()
public class Cart { ... }
Cart c = Cart.empty();
```

### `@RequiredArgsConstructor` — `lombok`

- **O que faz:** gera um construtor com um parâmetro para cada campo `final` (e cada campo `@NonNull` não
  inicializado), na ordem de declaração. Combinado com `@Component`, vira **injeção de dependências por construtor**
  sem escrever o construtor.
- **Onde pode ser usada:** classe.
- **Parâmetros:** `access`, `staticName`, `onConstructor` (ex.: `onConstructor_ = @Autowired`).
- **Variação:** `@AllArgsConstructor` (todos os campos).
- **No projeto:** controllers, `WebConfig`, `AuthInterceptor`, `AdminUserSeeder` e quase todos os commands/queries.
  Exceção: `Login`, que escreve o construtor à mão porque precisa calcular o `dummyHash` (um hash descartável
  usado para que o login com e-mail inexistente gaste o mesmo tempo que o com e-mail existente).

**Exemplo — quais campos entram no construtor:**

```java
@Component
@RequiredArgsConstructor
public class CreateProduct {
    private final ProductRepository products;        // final, sem valor      → ENTRA
    private final ProductVariantRepository variants; // final, sem valor      → ENTRA
    // Campos hipotéticos, só para mostrar a regra:
    private final int maxVariants = 200;             // final, já com valor   → fica fora
    private int counter;                             // não final             → fica fora
    private static final String X = "x";             // static                → fica fora
}

// Gerado:
public CreateProduct(ProductRepository products, ProductVariantRepository variants) {
    this.products = products;
    this.variants = variants;
}
// Como é o único construtor, o Spring injeta os dois beans nele.
```

**Exemplo — por que o `Login` escreve o construtor à mão:**

```java
@Component
public class Login {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CreateAccessToken createAccessToken;
    private final CreateRefreshToken createRefreshToken;
    private final String dummyHash;                           // não é um bean: é CALCULADO

    public Login(UserRepository users, PasswordEncoder passwordEncoder,
                 CreateAccessToken createAccessToken, CreateRefreshToken createRefreshToken) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.createAccessToken = createAccessToken;
        this.createRefreshToken = createRefreshToken;
        this.dummyHash = passwordEncoder.encode(Tokens.generate());
        // Com @RequiredArgsConstructor, dummyHash viraria um parâmetro String que o Spring tentaria injetar.
    }
}
```

**Exemplos de variações:**

```java
@RequiredArgsConstructor(onConstructor_ = @Autowired)   // → @Autowired public CreateProduct(...)
// útil quando a classe tem MAIS de um construtor e o Spring precisa saber qual usar

@RequiredArgsConstructor(staticName = "of")             // → private Money(...) + public static Money of(...)
public class Money {
    private final BigDecimal amount;
    private final String currency;
}
Money price = Money.of(new BigDecimal("59.90"), "BRL");

@AllArgsConstructor                                     // todos os campos, final ou não
public class Dimensions {
    private int width;
    private int height;
}
// → public Dimensions(int width, int height)

@Builder                                                // muito usado junto: construção por nome
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ProductFilter {
    private String search;
    private BigDecimal minPrice;
}
ProductFilter f = ProductFilter.builder().search("camisa").minPrice(new BigDecimal("10")).build();
```

### `@Slf4j` — `lombok.extern.slf4j`

- **O que faz:** cria um campo
  `private static final org.slf4j.Logger log = LoggerFactory.getLogger(Classe.class);`.
- **Onde pode ser usada:** classe/enum/record.
- **Parâmetro:** `topic` — nome do logger (padrão: nome da classe).
- **Variações para outras bibliotecas:** `@Log` (java.util.logging), `@Log4j2`, `@CommonsLog`, `@JBossLog`,
  `@Flogger`, `@XSlf4j`, `@CustomLog`.
- **No projeto:** `PruneExpiredTokens`, `RefreshSession`, `CreateAdminUser` e `GlobalExceptionHandler` (usam
  `log.info(...)`, `log.warn(...)`, `log.error(...)`).

**Exemplos de uso do `log` gerado:**

```java
@Slf4j
@Component
public class RefreshSession {
    public Optional<SessionResponse> handle(String token) {
        // {} são placeholders: a string só é montada se o nível estiver ativo
        log.warn("auth.refresh_token_reused user_id={} family_id={}", existing.getUserId(), existing.getFamilyId());

        log.debug("Refresh solicitado");          // só aparece com logging.level...=DEBUG

        try { ... } catch (Exception ex) {
            log.error("Falha ao renovar sessão", ex);   // exceção como ÚLTIMO argumento → imprime o stack trace
        }
    }
}

// Evite:
log.info("Removidos: " + count);    // concatena sempre, mesmo com INFO desligado
```

**Exemplos de variações:**

```java
@Slf4j(topic = "audit")     // logger chamado "audit" em vez do nome da classe
public class WriteAuditLog { ... }
// application.yml:  logging.level.audit: INFO   (controla todos os loggers "audit" de uma vez)

@Log4j2    // → org.apache.logging.log4j.Logger
@Log       // → java.util.logging.Logger
@CommonsLog// → org.apache.commons.logging.Log
// O Spring Boot usa SLF4J + Logback por padrão, por isso @Slf4j.
```

---

## 12. Anotações próprias do projeto

Ficam em `api/common/security/`. São anotações "marcadoras" (sem atributos), com
`@Retention(RetentionPolicy.RUNTIME)` para que o Spring as leia por reflexão. Elas não fazem nada sozinhas: quem
dá sentido a elas é o código que as procura.

### `@Authenticated`

- **Declaração:** `api/common/security/Authenticated.java` —
  `@Target({METHOD, TYPE})`, `@Retention(RUNTIME)`.
- **O que faz:** exige um header `Authorization: Bearer <access_token>` válido. Sem token, ou com token
  inválido/vencido → **401** (o cliente deve renovar a sessão com o refresh token e repetir).
- **Quem implementa:** `AuthInterceptor.preHandle` (um `HandlerInterceptor` registrado em `WebConfig` para
  `/api/**`). Ele verifica a anotação no método **ou na classe** do controller
  (`AnnotatedElementUtils.hasAnnotation` na classe), busca o usuário pelo token e guarda um `AuthUser` como
  atributo da requisição.
- **Onde pode ser usada:** métodos de controller ou a classe inteira do controller.
- **Parâmetros:** nenhum.
- **No projeto:** `AuthController.me` e `AuthController.changePassword`.

### `@AdminOnly`

- **Declaração:** `api/common/security/AdminOnly.java` — `@Target({METHOD, TYPE})`, `@Retention(RUNTIME)`.
- **O que faz:** tudo o que `@Authenticated` faz **e** exige que o usuário seja admin. Sem token → **401**; usuário
  comum → **403**. Não é preciso colocar `@Authenticated` junto: o interceptor já trata `@AdminOnly` como
  autenticado.
- **Onde pode ser usada:** métodos ou classe de controller.
- **Parâmetros:** nenhum.
- **No projeto:** todos os endpoints de escrita do `ProductController` (`store`, `update`, `destroy`,
  `storeVariant`, `updateVariant`, `destroyVariant`). As leituras (`index`, `show`) são públicas.

### `@CurrentUser`

- **Declaração:** `api/common/security/CurrentUser.java` — `@Target(PARAMETER)`, `@Retention(RUNTIME)`.
- **O que faz:** injeta no parâmetro o `AuthUser` da requisição atual (o que o `AuthInterceptor` guardou).
- **Quem implementa:** `CurrentUserArgumentResolver` (um `HandlerMethodArgumentResolver` registrado em
  `WebConfig`). Ele atende parâmetros que têm `@CurrentUser` **e** são do tipo `AuthUser`.
- **Onde pode ser usada:** parâmetros de método de controller do tipo `AuthUser`, **num método que tenha
  `@Authenticated` ou `@AdminOnly`**. Sem isso, não há usuário na requisição e o resolver lança 401 (é um erro de
  programação, não do cliente).
- **Parâmetros:** nenhum.
- **No projeto:** `AuthController.me(@CurrentUser AuthUser user)` e
  `AuthController.changePassword(@CurrentUser AuthUser user, ...)`.

**Exemplos das combinações das três anotações:**

```java
// 1. Público: sem anotação, o interceptor deixa passar
@GetMapping("/{productId}")
public ProductResponse show(@PathVariable Long productId)
// GET sem token → 200

// 2. Autenticado + usuário injetado (o par mais comum)
@Authenticated
@GetMapping("/me")
public UserResponse me(@CurrentUser AuthUser user)
// sem token → 401;  com token válido → 200 e user preenchido

// 3. Só admin
@AdminOnly
@PostMapping
public ProductResponse store(@Valid @RequestBody CreateProductRequest request)
// sem token → 401;  token de usuário comum → 403;  token de admin → 201

// 4. Só admin E precisando saber quem é (ex.: registrar o autor)
@AdminOnly
@DeleteMapping("/{productId}")
public void destroy(@PathVariable Long productId, @CurrentUser AuthUser admin)
// @AdminOnly já autentica, então @CurrentUser funciona sem @Authenticated

// 5. Na classe: vale para todos os métodos do controller
@AdminOnly
@RestController
@RequestMapping("/api/admin/reports")
public class ReportController {
    @GetMapping("/sales") ...      // admin
    @GetMapping("/stock") ...      // admin
}
// Não existe um "@Public" para liberar um método específico: o AuthInterceptor procura a anotação no método
// OU na classe. Se um método precisa ser público, a anotação deve ficar nos métodos, não na classe.

// 6. ERRO de programação: @CurrentUser sem @Authenticated/@AdminOnly
@GetMapping("/orders")
public List<OrderResponse> orders(@CurrentUser AuthUser user)
// O interceptor não autentica → não há AuthUser na requisição → o resolver responde 401 SEMPRE,
// mesmo com token válido.
```

**Como criar uma anotação semelhante:**

```java
@Target(ElementType.METHOD)            // onde pode ser usada
@Retention(RetentionPolicy.RUNTIME)    // visível por reflexão
public @interface RateLimited {
    int perMinute() default 60;        // atributos viram "parâmetros" da anotação
}
// Uso: @RateLimited(perMinute = 10)
// Leitura (ex.: num interceptor): handlerMethod.getMethodAnnotation(RateLimited.class).perMinute()
```

Atributos de anotação só podem ser primitivos, `String`, `Class`, enums, outras anotações ou arrays desses tipos.
Um atributo chamado `value` pode ser passado sem nome (`@RateLimited(10)` se o atributo se chamar `value`).

---

## 13. Testes (JUnit 5 e Spring Boot Test)

### `@Test` — `org.junit.jupiter.api`

- **O que faz:** marca um método como caso de teste. O JUnit cria uma **nova instância da classe para cada teste**.
- **Onde pode ser usada:** métodos não `private`, não `static`, retorno `void`.
- **Parâmetros:** nenhum (o JUnit 4 tinha `expected`/`timeout`; no 5 usa-se `assertThrows` e `@Timeout`).
- **Variações:** `@ParameterizedTest` (com `@ValueSource`, `@CsvSource`...), `@RepeatedTest`, `@TestFactory`,
  `@Disabled`, `@DisplayName`, `@Nested`, `@Tag`.
- **No projeto:** `test/ApplicationTests.java` (`contextLoads`), `test/auth/AuthApiTest.java` e
  `test/product/ProductApiTest.java`.

**Exemplos das variações:**

```java
// @Test simples, com nome legível no relatório
@Test
@DisplayName("POST /api/products sem token responde 401")
void createWithoutToken() throws Exception { ... }

// Exceção esperada (substitui o "expected" do JUnit 4)
@Test
void rejectsUnknownProduct() {
    ApiException ex = assertThrows(ApiException.class, () -> getProductById.handle(999L));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
}

// @ParameterizedTest: o mesmo teste com várias entradas
@ParameterizedTest
@ValueSource(strings = {"", " ", "ana", "ana.loja.com"})
void rejectsInvalidEmail(String email) throws Exception { ... }   // roda 4 vezes

@ParameterizedTest
@CsvSource({
    "1, 20, 20",     // page, size, itens esperados
    "2, 20, 5",
    "1, 100, 25"
})
void paginates(int page, int size, int expected) throws Exception { ... }

@ParameterizedTest
@NullAndEmptySource                 // roda com null e ""
@ValueSource(strings = "   ")       // e com "   "
void rejectsBlankName(String name) throws Exception { ... }

@ParameterizedTest
@EnumSource(HttpMethod.class)       // uma execução por valor do enum

// Outras
@RepeatedTest(5)                    // roda 5 vezes (útil para caçar teste instável)
@Disabled("Aguardando correção do bug X")   // pula, mostrando o motivo
@Tag("slow")                        // filtra pela tag: mvn test -Dgroups=slow
@Timeout(2)                         // falha se passar de 2 s

// @Nested: agrupa cenários; a classe interna herda o @BeforeEach da externa
class ProductApiTest extends IntegrationTest {
    @Nested
    class WhenAdmin {
        @Test void canCreate() { ... }
        @Test void canDelete() { ... }
    }
    @Nested
    class WhenCommonUser {
        @Test void cannotCreate() { ... }   // espera 403
    }
}
```

### `@BeforeEach` — `org.junit.jupiter.api`

- **O que faz:** executa o método antes de **cada** `@Test` (inclusive os das subclasses).
- **Onde pode ser usada:** métodos não `private`, não `static`.
- **Parâmetros:** nenhum.
- **Variações:** `@AfterEach` (depois de cada teste), `@BeforeAll`/`@AfterAll` (uma vez por classe, `static` por
  padrão).
- **No projeto:** `test/IntegrationTest.java` — `cleanDatabase()` faz `TRUNCATE ... RESTART IDENTITY CASCADE` em
  todas as tabelas, garantindo que cada teste comece com o banco vazio.

**Exemplos das variações e da ordem de execução:**

```java
abstract class IntegrationTest {
    @BeforeAll  static void beforeAll()  { }   // 1. uma vez, antes de todos (static)
    @BeforeEach void cleanDatabase()     { }   // 2. antes de CADA teste (o do projeto)
    @AfterEach  void afterEach()         { }   // 4. depois de CADA teste, mesmo se falhou
    @AfterAll   static void afterAll()   { }   // 5. uma vez, no fim
}

class ProductApiTest extends IntegrationTest {
    @BeforeEach void createAdmin() { }         // roda DEPOIS do cleanDatabase da superclasse
    @Test void createsProduct() { }            // 3.
}
// Ordem por teste: cleanDatabase → createAdmin → createsProduct → afterEach

// @BeforeAll sem static: uma instância da classe para todos os testes
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReportTest {
    @BeforeAll void loadFixtures() { }         // agora pode ser de instância
}
// Cuidado: com PER_CLASS, campos da classe passam a ser compartilhados entre os testes.
```

### `@SpringBootTest` — `org.springframework.boot.test.context`

- **O que faz:** sobe o **contexto completo** da aplicação (todos os beans, banco, Flyway...) para o teste. O
  contexto é reaproveitado (cacheado) entre classes de teste com a mesma configuração.
- **Onde pode ser usada:** classe de teste (herdada pelas subclasses).
- **Parâmetros:**
  - `properties`/`value`: propriedades que sobrescrevem as do `application.yml` só nesse teste;
  - `classes`: quais classes de configuração carregar (padrão: procura a `@SpringBootConfiguration`);
  - `webEnvironment`: `MOCK` (padrão; ambiente web simulado, sem servidor real), `RANDOM_PORT`, `DEFINED_PORT`,
    `NONE`;
  - `args`: argumentos de linha de comando;
  - `useMainMethod`: se deve passar pelo `main` da aplicação.
- **Variações mais leves ("test slices"):** `@WebMvcTest` (só a camada web), `@DataJpaTest` (só JPA),
  `@JsonTest` etc.
- **No projeto:** `test/IntegrationTest.java` — `@SpringBootTest(properties = "app.seed.admin.email=")`. Esvaziar o
  e-mail desliga o `AdminUserSeeder` durante os testes (ele só roda com nome, e-mail e senha preenchidos).

**Exemplos de variações:**

```java
// properties: uma ou várias
@SpringBootTest(properties = "app.seed.admin.email=")                         // o do projeto
@SpringBootTest(properties = {"app.seed.admin.email=", "app.auth.access-token-ttl-minutes=1"})
// Cada combinação diferente de properties cria OUTRO contexto (não reaproveita o cache) → testes mais lentos.
// Por isso o projeto concentra a configuração em IntegrationTest e todas as classes herdam dela.

// webEnvironment
@SpringBootTest                                                        // MOCK: usa MockMvc, sem porta
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealHttpTest {
    @LocalServerPort int port;     // Tomcat de verdade numa porta livre; chame http://localhost:{port}/api/...
}
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)  // sem camada web: só beans e banco

// classes: carregar só parte da aplicação
@SpringBootTest(classes = PasswordConfig.class)
class PasswordConfigTest {
    @Autowired PasswordEncoder encoder;    // só os beans de PasswordConfig existem
}
```

**Exemplos dos "test slices" (mais leves):**

```java
// Só a camada web: controller, advice, interceptors, conversores. Sem banco.
@WebMvcTest(ProductController.class)
class ProductControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ListProducts listProducts;            // as dependências viram mocks
    @MockitoBean GetProductById getProductById;
    @MockitoBean FindUserByAccessToken findUser;       // pedida pelo AuthInterceptor
    // ... e as demais que o controller recebe no construtor

    @Test
    void show() throws Exception {
        when(getProductById.handle(1L)).thenReturn(someProductResponse);
        mvc.perform(get("/api/products/1")).andExpect(status().isOk());
    }
}

// Só JPA: entidades, repositórios, Flyway. Cada teste roda em transação com rollback no fim.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)   // usa o Postgres, não um banco em memória
class ProductRepositoryTest {
    @Autowired ProductRepository products;
}
```

### `@AutoConfigureMockMvc` — `org.springframework.boot.webmvc.test.autoconfigure`

- **O que faz:** configura um bean `MockMvc`, que executa requisições HTTP simuladas contra os controllers (passando
  por interceptors, validação, handlers de exceção e serialização), sem abrir porta.
- **Onde pode ser usada:** classe de teste (junto de `@SpringBootTest`; `@WebMvcTest` já inclui).
- **Parâmetros:** `addFilters` (padrão `true`; registra os filtros servlet), `printOnlyOnFailure` (padrão `true`),
  `print` (para onde imprimir requisição/resposta), `webClientEnabled`, `webDriverEnabled`.
- **No projeto:** `test/IntegrationTest.java`; o `MockMvc` é injetado com `@Autowired` e usado pelo helper
  `perform(...)`.

**Exemplo de uso do `MockMvc`:**

```java
mvc.perform(post("/api/products")
        .header("Authorization", "Bearer " + adminToken)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
            {"name": "Camiseta", "options": [], "variants": [{"sku": "CAM-01", "price": 59.9, "stock": 10}]}
            """))
    .andExpect(status().isCreated())                          // 201 do @ResponseStatus
    .andExpect(jsonPath("$.name").value("Camiseta"))
    .andExpect(jsonPath("$.variants[0].price").value(59.90));
```

**Exemplos de variações:**

```java
@AutoConfigureMockMvc                              // o do projeto
@AutoConfigureMockMvc(printOnlyOnFailure = false)  // imprime requisição/resposta SEMPRE (bom para depurar)
@AutoConfigureMockMvc(addFilters = false)          // não registra filtros servlet (CORS, Spring Security...)
// Neste projeto addFilters = false NÃO desligaria a autenticação: ela é um HandlerInterceptor, não um Filter.
```

---

## 14. Tabela-resumo

| Anotação | Origem | Target | Usada em |
|---|---|---|---|
| `@Override` | Java | método | interceptor, resolver, config, seeder |
| `@Target` | Java | anotação | `Authenticated`, `AdminOnly`, `CurrentUser` |
| `@Retention` | Java | anotação | `Authenticated`, `AdminOnly`, `CurrentUser` |
| `@SpringBootApplication` | Spring Boot | classe | `Application` |
| `@ConfigurationPropertiesScan` | Spring Boot | classe | `Application` |
| `@ConfigurationProperties` | Spring Boot | classe/record, `@Bean` | `AuthProperties`, `AdminSeedProperties` |
| `@Component` | Spring | classe | commands, queries, interceptor, resolver, seeder |
| `@Configuration` | Spring | classe | `PasswordConfig`, `WebConfig` |
| `@Bean` | Spring | método | `PasswordConfig.passwordEncoder` |
| `@Autowired` | Spring | construtor/campo/método/parâmetro | `IntegrationTest` |
| `@EnableScheduling` | Spring | classe | `Application` |
| `@Scheduled` | Spring | método | `PruneExpiredTokens.handle` |
| `@RestController` | Spring MVC | classe | `AuthController`, `ProductController` |
| `@RequestMapping` | Spring MVC | classe/método | controllers |
| `@GetMapping` / `@PostMapping` / `@PutMapping` / `@DeleteMapping` | Spring MVC | método | controllers |
| `@PathVariable` | Spring MVC | parâmetro | `ProductController` |
| `@RequestParam` | Spring MVC | parâmetro | `ProductController.index` |
| `@RequestBody` | Spring MVC | parâmetro | controllers |
| `@ResponseStatus` | Spring MVC | método/classe de exceção | controllers |
| `@RestControllerAdvice` | Spring MVC | classe | `GlobalExceptionHandler` |
| `@ExceptionHandler` | Spring MVC | método | `GlobalExceptionHandler` |
| `@Transactional` | Spring Tx | classe/método | commands e queries |
| `@Query` | Spring Data JPA | método de repositório | repositórios |
| `@Modifying` | Spring Data JPA | método de repositório | repositórios de tokens |
| `@Lock` | Spring Data JPA | método de repositório | `RefreshTokenRepository` |
| `@EntityGraph` | Spring Data JPA | método de repositório | `ProductRepository` |
| `@Entity` | JPA | classe | entidades |
| `@Table` | JPA | classe | entidades |
| `@Id` | JPA | campo/getter | entidades |
| `@GeneratedValue` | JPA | campo/getter | entidades |
| `@Column` | JPA | campo/getter | entidades |
| `@OneToMany` | JPA | campo/getter | `Product.variants` |
| `@ManyToOne` | JPA | campo/getter | `ProductVariant.product` |
| `@JoinColumn` | JPA | campo/getter | `ProductVariant.product` |
| `@OrderBy` | JPA | campo de coleção | `Product.variants` |
| `@CreationTimestamp` | Hibernate | campo | `createdAt` |
| `@UpdateTimestamp` | Hibernate | campo | `updatedAt` |
| `@JdbcTypeCode` | Hibernate | campo | `Product.options`, `ProductVariant.attributes` |
| `@Valid` | Bean Validation | parâmetro/campo/tipo | controllers, `CreateProductRequest` |
| `@NotNull` | Bean Validation | campo/parâmetro/tipo | `VariantRequest` |
| `@NotBlank` | Bean Validation | campo/parâmetro/tipo | DTOs |
| `@NotEmpty` | Bean Validation | campo/parâmetro/tipo | `CreateProductRequest.variants` |
| `@Size` | Bean Validation | campo/parâmetro/tipo | DTOs |
| `@Email` | Bean Validation | campo/parâmetro/tipo | `RegisterRequest.email` |
| `@Min` | Bean Validation | campo/parâmetro/tipo | `VariantRequest.stock` |
| `@DecimalMin` | Bean Validation | campo/parâmetro/tipo | `VariantRequest.price` |
| `@Digits` | Bean Validation | campo/parâmetro/tipo | `VariantRequest.price` |
| `@Getter` | Lombok | classe/campo | entidades, `ApiException` |
| `@Setter` | Lombok | classe/campo | entidades |
| `@NoArgsConstructor` | Lombok | classe | entidades |
| `@RequiredArgsConstructor` | Lombok | classe | beans com dependências |
| `@Slf4j` | Lombok | classe | classes que logam |
| `@Authenticated` | Projeto | classe/método | `AuthController` |
| `@AdminOnly` | Projeto | classe/método | `ProductController` |
| `@CurrentUser` | Projeto | parâmetro | `AuthController` |
| `@Test` | JUnit 5 | método | testes |
| `@BeforeEach` | JUnit 5 | método | `IntegrationTest` |
| `@SpringBootTest` | Spring Boot Test | classe | `IntegrationTest` |
| `@AutoConfigureMockMvc` | Spring Boot Test | classe | `IntegrationTest` |

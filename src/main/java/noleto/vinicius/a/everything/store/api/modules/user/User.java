package noleto.vinicius.a.everything.store.api.modules.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String email;

    /** Telefone com DDD, só dígitos (10 ou 11); opcional. */
    private String phone;

    /** CPF, só dígitos (11); opcional. Vai como pagador na cobrança Pix. */
    private String document;

    /** Hash BCrypt. Só {@code SetUserPassword} e a criação da conta gravam. */
    @Column(nullable = false)
    private String password;

    /** Só {@code CreateAdminUser} liga; nenhum endpoint recebe a coluna. */
    @Setter(AccessLevel.NONE)
    @Column(name = "is_admin", nullable = false)
    private boolean admin;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public User(String name, String email, String passwordHash) {
        this.name = name;
        this.email = email;
        this.password = passwordHash;
    }

    /** E-mail como é gravado e buscado: sem espaços nas pontas, em minúsculas (independente do locale da JVM). */
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** Ponto único de promoção a admin, usado só pela semente. */
    public void promoteToAdmin() {
        this.admin = true;
    }
}

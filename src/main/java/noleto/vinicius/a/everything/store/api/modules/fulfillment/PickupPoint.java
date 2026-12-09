package noleto.vinicius.a.everything.store.api.modules.fulfillment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Loja física onde o cliente retira o pedido. Cadastrada por migration (ainda não há tela de admin). */
@Entity
@Table(name = "pickup_points")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PickupPoint {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String street;

    @Column(nullable = false)
    private String number;

    private String complement;

    @Column(nullable = false)
    private String district;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String state;

    @Column(name = "postal_code", nullable = false)
    private String postalCode;

    @Column(name = "opening_hours", nullable = false)
    private String openingHours;

    @Column(name = "ready_in_days", nullable = false)
    private int readyInDays;

    @Column(nullable = false)
    private boolean active;
}

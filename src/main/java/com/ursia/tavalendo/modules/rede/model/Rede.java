package com.ursia.tavalendo.modules.rede.model;

import com.ursia.tavalendo.core.base.EntidadeBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Rede de lojas. Agrupa estabelecimentos e é a unidade de escopo do {@code GERENTE_REDE}.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "redes")
public class Rede extends EntidadeBase<Long> {

    @Column(nullable = false, length = 150)
    private String nome;
}

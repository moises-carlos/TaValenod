package com.ursia.tavalendo;

import com.ursia.tavalendo.modules.notificacao.model.DispositivoPush;
import com.ursia.tavalendo.modules.notificacao.repository.DispositivoPushRepository;
import com.ursia.tavalendo.modules.produto.model.Produto;
import com.ursia.tavalendo.modules.produto.model.SituacaoValidade;
import com.ursia.tavalendo.modules.produto.repository.ProdutoRepository;
import com.ursia.tavalendo.modules.usuario.model.Estabelecimento;
import com.ursia.tavalendo.modules.usuario.model.Role;
import com.ursia.tavalendo.modules.usuario.model.Usuario;
import com.ursia.tavalendo.modules.usuario.repository.EstabelecimentoRepository;
import com.ursia.tavalendo.modules.usuario.repository.UsuarioRepository;
import com.ursia.tavalendo.modules.usuario.service.AnonimizacaoUsuarioService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Retenção LGPD: usuários desativados são anonimizados; ativos e já anonimizados não são afetados. */
@SpringBootTest
@AutoConfigureTestDatabase
@Transactional
class AnonimizacaoUsuarioServiceTest {

    @Autowired private AnonimizacaoUsuarioService servico;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private EstabelecimentoRepository estabelecimentoRepository;
    @Autowired private ProdutoRepository produtoRepository;
    @Autowired private DispositivoPushRepository dispositivoPushRepository;
    @Autowired private EntityManager em;

    private Usuario usuario(String email, boolean ativo, Estabelecimento loja) {
        Usuario u = usuarioRepository.save(Usuario.builder().nome("Maria Silva").email(email)
                .senha("hash-bcrypt").role(Role.OPERADOR).estabelecimento(loja).build());
        u.setAtivo(ativo);
        return usuarioRepository.save(u);
    }

    @Test
    void deveAnonimizarSoInativosAntigosELimparDadosVinculados() {
        Estabelecimento loja = estabelecimentoRepository.save(
                Estabelecimento.builder().nome("Loja").cnpj("60000000000001").build());
        Usuario saiu = usuario("maria@teste.com", false, loja);
        Usuario ativo = usuario("joao@teste.com", true, loja);
        Produto produto = produtoRepository.save(Produto.builder().nome("Leite").quantidade(1)
                .dataValidade(LocalDate.now().plusDays(3)).situacaoValidade(SituacaoValidade.CRITICO)
                .estabelecimento(loja).build());
        dispositivoPushRepository.save(DispositivoPush.builder().usuario(saiu).tokenExpo("ExponentPushToken[x]").plataforma("android").criadoEm(LocalDateTime.now()).build());
        em.flush();
        // a auditoria registrou o e-mail de quem cadastrou o produto
        em.createNativeQuery("UPDATE produtos SET criado_por = 'maria@teste.com' WHERE id = :id")
                .setParameter("id", produto.getId()).executeUpdate();

        int tratados = servico.anonimizarInativosAntesDe(LocalDateTime.now().plusDays(1));

        assertThat(tratados).isEqualTo(1);
        em.clear();
        Usuario anonimizado = usuarioRepository.findById(saiu.getId()).orElseThrow();
        assertThat(anonimizado.getNome()).isEqualTo("Usuário anonimizado");
        assertThat(anonimizado.getEmail()).isEqualTo("anonimo-" + saiu.getId() + "@anonimizado.invalid");
        assertThat(anonimizado.getSenha()).isEqualTo("!");
        assertThat(anonimizado.getAtivo()).isFalse();
        assertThat(dispositivoPushRepository.findByUsuarioId(saiu.getId())).isEmpty();
        assertThat(produtoRepository.findById(produto.getId()).orElseThrow().getCriadoPor())
                .isEqualTo(anonimizado.getEmail());
        assertThat(usuarioRepository.findById(ativo.getId()).orElseThrow().getEmail()).isEqualTo("joao@teste.com");

        // idempotente: segunda execução não trata ninguém
        assertThat(servico.anonimizarInativosAntesDe(LocalDateTime.now().plusDays(1))).isZero();
    }

    @Test
    void naoDeveAnonimizarInativoDentroDoPrazoDeRetencao() {
        usuario("recente@teste.com", false, null);

        assertThat(servico.anonimizarInativosAntesDe(LocalDateTime.now().minusDays(365))).isZero();
        assertThat(usuarioRepository.findAll()).anyMatch(u -> u.getEmail().equals("recente@teste.com"));
    }
}

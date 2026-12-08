package com.ursia.tavalendo.core.base;

import org.springframework.http.ResponseEntity;

import java.io.Serializable;
import java.util.List;

/**
 * Controller REST genérico abstrato que fornece a lógica básica de listagem,
 * busca por ID e exclusão lógica, retornando respostas padronizadas em {@link RespostaApi}.
 *
 * <p>Os métodos NÃO possuem mapeamento HTTP de propósito: expor rotas herdadas sem
 * checagem de papel ou de estabelecimento permitiria acesso entre lojas. Cada controller
 * concreto deve sobrescrever e anotar explicitamente o que expõe, com {@code @PreAuthorize}
 * e/ou isolamento por estabelecimento.
 *
 * @param <T>  Tipo da entidade de domínio.
 * @param <ID> Tipo do identificador da entidade.
 * @param <R>  Tipo do DTO de resposta (ResponseDTO) retornado ao cliente.
 */
public abstract class
ControllerGenerico<T extends EntidadeBase<ID>, ID extends Serializable, R> {

    protected final ServiceGenerico<T, ID> service;

    protected ControllerGenerico(ServiceGenerico<T, ID> service) {
        this.service = service;
    }

    protected abstract R paraResponseDTO(T entidade);

    public ResponseEntity<RespostaApi<List<R>>> listarTodos() {
        List<R> lista = service.listarTodos().stream()
                .map(this::paraResponseDTO)
                .toList();
        return ResponseEntity.ok(RespostaApi.sucesso(lista, "Registros listados com sucesso."));
    }

    public ResponseEntity<RespostaApi<R>> buscarPorId(ID id) {
        R resposta = paraResponseDTO(service.buscarPorId(id));
        return ResponseEntity.ok(RespostaApi.sucesso(resposta, "Registro encontrado com sucesso."));
    }

    public ResponseEntity<RespostaApi<Void>> deletar(ID id) {
        service.deletar(id);
        return ResponseEntity.ok(RespostaApi.sucesso(null, "Registro removido com sucesso."));
    }
}

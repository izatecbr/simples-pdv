package simplespdv.app.cadastros.grupo;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.cadastros.grupo.resource.GrupoRequest;
import simplespdv.app.cadastros.grupo.resource.GrupoResponse;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.ConsultaException;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;
import simplespdv.infra.util.Validacoes;

import java.util.Objects;

// Grupos de produtos da empresa: incluir, alterar, excluir e consultar
@Slf4j
@Service
public class GrupoService {
    @Autowired
    private GrupoRepository repository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;

    @Transactional
    public Integer incluir(GrupoRequest requisicao) {
        return gravar(new GrupoEntity(), requisicao);
    }

    @Transactional
    public Integer alterar(Integer id, GrupoRequest requisicao) {
        return gravar(buscarEntity(id), requisicao);
    }

    private Integer gravar(GrupoEntity entidade, GrupoRequest requisicao) {
        Validacoes.requerido(requisicao.getNome(), "Nome");
        String nome = requisicao.getNome().trim();
        Integer empresa = requisicaoInfo.getEmpresa();
        // na inclusão o id ainda é nulo (0 não existe)
        Integer id = entidade.getId() == null ? 0 : entidade.getId();
        // subgrupo: o pai é um grupo (não subgrupo) da empresa, nunca ele mesmo; um grupo com subgrupos não vira subgrupo
        Integer pai = requisicao.getPai();
        if (pai != null) {
            GrupoEntity grupoPai = repository.findById(pai)
                    .filter(g -> Objects.equals(g.getEmpresa(), empresa))
                    .orElseThrow(() -> new RegistroIncompativelException("Grupo pai não localizado"));
            if (grupoPai.isSubgrupo() || Objects.equals(pai, id))
                throw new RegistroIncompativelException("O subgrupo pertence a um grupo (não a outro subgrupo)");
            if (entidade.getId() != null && repository.existsByPai(entidade.getId()))
                throw new RegistroIncompativelException("Este grupo tem subgrupos: não pode virar subgrupo");
        }
        // nome único entre os grupos e entre os subgrupos do mesmo grupo
        if (repository.nomeEmUso(empresa, Textos.localiza(50, nome), id, pai))
            throw new BusinessException("Grupo duplicado", pai == null
                    ? "Já existe um grupo com este nome nesta empresa."
                    : "Já existe um subgrupo com este nome neste grupo.");

        entidade.setEmpresa(empresa);
        entidade.setNome(nome);
        entidade.setInativo(requisicao.isInativo());
        entidade.setSubgrupo(pai != null);
        entidade.setPai(pai);
        repository.saveAndFlush(entidade);
        log.info("Grupo gravado: Id:{}, Nome:{}", entidade.getId(), entidade.getNome());
        return entidade.getId();
    }

    // só exclui o grupo sem produtos; com produtos, a saída é inativar
    @Transactional
    public void excluir(Integer id) {
        GrupoEntity entidade = buscarEntity(id);
        try {
            repository.delete(entidade);
            repository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException("Grupo em uso",
                    "Há produtos ou subgrupos neste grupo. Mude-os de grupo ou inative o grupo.");
        }
        log.info("Grupo excluído: Id:{}, Nome:{}", entidade.getId(), entidade.getNome());
    }

    public GrupoEntity buscarEntity(Integer id) {
        GrupoEntity entidade = repository.findById(id).orElseThrow(RegistroNaoLocalizadoException::new);
        if (!Objects.equals(entidade.getEmpresa(), requisicaoInfo.getEmpresa()))
            throw new RegistroNaoLocalizadoException();
        return entidade;
    }

    // ativos = true: só os ativos (para a escolha no cadastro de produtos)
    public Page<GrupoResponse> listar(String localiza, boolean ativos, Pageable pageable) {
        try {
            String texto = Textos.localiza(localiza);
            return ativos
                    ? repository.findByEmpresaAndInativoFalseAndLocalizaContaining(requisicaoInfo.getEmpresa(), texto, pageable)
                    : repository.findByEmpresaAndLocalizaContaining(requisicaoInfo.getEmpresa(), texto, pageable);
        } catch (Exception e) {
            log.error("##ERRO:GrupoService.listar: Ao tentar listar grupos", e);
            throw new ConsultaException("Grupos");
        }
    }
}

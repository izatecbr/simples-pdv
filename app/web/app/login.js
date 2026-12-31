// Tela de boas-vindas do Simples PDV, no espírito das telas de entrada dos desktops antigos: faixa de cima e de baixo,
// a marca à esquerda e, à direita, o usuário, a senha e a seta verde. Login na API
// (/acessos/login); mais de uma empresa: cada uma vira um cartão para clicar. Senha temporária se troca no izapay-web
window.Iza = window.Iza || {}

Iza.login = (function () {
  var raiz = null
  var dados = null

  var LOJA = '<svg viewBox="0 0 48 48" aria-hidden="true"><rect width="48" height="48" rx="6" fill="#fff"/>'
    + '<path d="M8 20h32v22H8z" fill="#f3c25a"/><path d="M6 12h36l-2 8H8z" fill="#e0532f"/><rect x="20" y="28" width="8" height="14" fill="#7a4a1f"/></svg>'

  function html(t) { return Iza.fmt.html(t) }

  function montar() {
    raiz = document.createElement('div')
    raiz.className = 'bv'
    raiz.innerHTML = ''
      + '<div class="bv-topo"></div>'
      + '<div class="bv-meio">'
      + '  <div class="bv-esquerda">'
      + '    <div class="bv-marca"><span class="bv-logo"></span><div><b>Simples</b> PDV<small>by IzaPay</small></div></div>'
      + '    <p class="bv-dica" id="bv-dica">Para começar, entre com o seu usuário</p>'
      + '  </div>'
      + '  <div class="bv-divisa"></div>'
      + '  <div class="bv-direita" id="bv-direita"></div>'
      + '</div>'
      + '<div class="bv-base">'
      + '  <span class="bv-tema">Tema: <a href="#" data-tema="azul">Azul</a> · <a href="#" data-tema="cinza">Cinza</a> · <a href="#" data-tema="moderno-azul">Moderno azul</a> · <a href="#" data-tema="moderno-grafite">Moderno grafite</a></span>'
      + '  <span class="bv-rodape">Depois de entrar, os cadastros abrem em janelas na área de trabalho.</span>'
      + '</div>'
    document.body.appendChild(raiz)
    raiz.querySelectorAll('[data-tema]').forEach(function (a) {
      if (a.getAttribute('data-tema') === window.SIMPLES_TEMA)
        a.className = 'ativo'
      a.addEventListener('click', function (e) { e.preventDefault(); Iza.desktop.trocarTema(a.getAttribute('data-tema')) })
    })
  }

  // 1º passo: o cartão com usuário e senha
  function cartaoAcesso() {
    dados = null
    document.getElementById('bv-dica').textContent = 'Para começar, entre com o seu usuário'
    var direita = document.getElementById('bv-direita')
    direita.innerHTML = ''
      + '<form class="bv-cartao" id="bv-form" autocomplete="on">'
      + '  <div class="bv-campos">'
      + '    <input id="bv-usuario" placeholder="Usuário" autocomplete="username" autocapitalize="none" spellcheck="false">'
      + '    <div class="bv-linha">'
      + '      <input id="bv-senha" type="password" placeholder="Senha" autocomplete="current-password">'
      + '      <button type="submit" class="bv-ir" title="Entrar" aria-label="Entrar"></button>'
      + '    </div>'
      + '    <div class="bv-erro" id="bv-erro"></div>'
      + '  </div>'
      + '</form>'
    document.getElementById('bv-form').addEventListener('submit', function (e) { e.preventDefault(); entrar() })
    setTimeout(function () { document.getElementById('bv-usuario').focus() }, 50)
  }

  function erro(texto) {
    var el = document.getElementById('bv-erro')
    if (el)
      el.textContent = texto || ''
  }

  function entrar() {
    var usuario = document.getElementById('bv-usuario').value.trim()
    var senha = document.getElementById('bv-senha').value
    if (!usuario || !senha)
      return erro('Informe usuário e senha.')
    var form = document.getElementById('bv-form')
    form.classList.add('bv-carregando')
    erro('Entrando...')
    Iza.api.post('/acessos/login', { usuario: usuario, senha: senha }).then(function (resposta) {
      form.classList.remove('bv-carregando')
      if (!resposta.success || !resposta.body || !resposta.body.token)
        return erro((resposta.status && resposta.status.message) || 'Usuário ou senha inválidos.')
      var sessao = resposta.body
      if (sessao.trocarSenha)
        return erro('Senha temporária: defina a definitiva pelo izapay-web e volte aqui.')
      var empresas = sessao.empresas || (sessao.empresa ? [sessao.empresa] : [])
      if (empresas.length > 1) {
        sessao.empresas = empresas
        return escolherEmpresa(sessao)
      }
      concluir(sessao, empresas[0])
    })
  }

  // 2º passo (mais de uma empresa): um cartão por empresa, como a lista de usuários da tela de boas-vindas
  function escolherEmpresa(sessao) {
    dados = sessao
    document.getElementById('bv-dica').textContent = 'Olá, ' + ((sessao.usuario && sessao.usuario.nome) || '') + '. Clique na empresa'
    var direita = document.getElementById('bv-direita')
    direita.innerHTML = '<div class="bv-lista">' + sessao.empresas.map(function (e, i) {
      var padrao = sessao.empresa && sessao.empresa.id === e.id
      return '<button type="button" class="bv-cartao bv-empresa" data-i="' + i + '">'
        + '<span class="bv-avatar">' + LOJA + '</span>'
        + '<span class="bv-nome">' + html(e.nome) + (padrao ? '<small>padrão</small>' : '') + '</span></button>'
    }).join('') + '</div><a href="#" class="bv-voltar" id="bv-voltar">← Entrar com outro usuário</a>'
    direita.querySelectorAll('.bv-empresa').forEach(function (b) {
      b.addEventListener('click', function () { concluir(dados, dados.empresas[Number(b.getAttribute('data-i'))]) })
    })
    document.getElementById('bv-voltar').addEventListener('click', function (e) { e.preventDefault(); cartaoAcesso() })
    var primeiro = direita.querySelector('.bv-empresa')
    if (primeiro)
      primeiro.focus()
  }

  function concluir(sessao, empresa) {
    Iza.pdv.desligar()
    Iza.sessao.entrar(sessao, empresa)
    raiz.classList.add('bv-saindo')
    setTimeout(function () {
      raiz.parentNode && raiz.parentNode.removeChild(raiz)
      raiz = null
      Iza.desktop.abrir()
    }, 350)
  }

  return {
    abrir: function () {
      if (!raiz)
        montar()
      cartaoAcesso()
    },
  }
})()

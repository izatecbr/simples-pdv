// Comercialização › Autoatendimento (núcleo novo): a tela cheia em que o próprio cliente compra. Um passo de cada vez:
//   inicio     as boas-vindas, com a imagem da loja (web/imagens/boas-vindas.png: troque o arquivo por outra)
//   venda      passa o código de barras; vê os itens e o total
//   cpf        CPF na nota, se quiser
//   pagar      escolhe Pix, Débito, Crédito ou Ticket
//   aguardando o pagamento na maquininha (desligada, é simulado: 3 segundos e aprova)
//   concluindo grava a venda (baixa o saldo) e emite a NFC-e
//   fim        a nota na tela por alguns segundos e volta ao início para o próximo cliente
// Alguém da loja entra no sistema e abre; dali em diante só se sai pelo Acessar (discreto, no início), com usuário e senha.
// Se a página recarrega, volta para cá
// A nota nunca prende o cliente: se demorar ou falhar, a venda vale e a nota se resolve em Vendas
window.Iza = window.Iza || {}

Iza.pdv = (function () {
  var PAGAMENTO_SIMULADO = 3000 // ms
  var CONSULTA_PAGAMENTO = 1000 // ms
  var ESPERA_NOTA = 20000 // ms: passou disso, o cliente é liberado (a emissão continua no servidor)
  var FIM = 12 // segundos na tela final
  var SEM_USO = 60 // segundos sem ninguém tocar (e sem itens): volta ao início
  var RENOVAR = 30 * 60000 // ms: a sessão é renovada enquanto a tela está aberta
  var LIGADO = 'simples-pdv-autoatendimento'
  var FIM_COM_NOTA = 30 // com o QR Code na tela: dá tempo de abrir a câmera
  var FRACIONADAS = ['KG', 'G', 'GR', 'L', 'LT', 'ML', 'M']
  // desativado: aparece apagado, sem poder escolher
  var MEIOS = [
    { id: 'PIX', nome: 'Pix', icone: '<svg viewBox="0 0 48 48"><path d="M24 5l19 19-19 19L5 24z" fill="#32bcad"/><path d="M24 14l10 10-10 10-10-10z" fill="#fff"/></svg>' },
    { id: 'DEBITO', nome: 'Débito', icone: '<svg viewBox="0 0 48 48"><rect x="4" y="10" width="40" height="28" rx="4" fill="#3d7bd9"/><rect x="4" y="16" width="40" height="6" fill="#1d3f78"/><rect x="9" y="29" width="12" height="4" rx="1" fill="#fff"/></svg>' },
    { id: 'CREDITO', nome: 'Crédito', icone: '<svg viewBox="0 0 48 48"><rect x="4" y="10" width="40" height="28" rx="4" fill="#e9a13b"/><rect x="4" y="16" width="40" height="6" fill="#7a4a1f"/><rect x="9" y="29" width="12" height="4" rx="1" fill="#fff"/></svg>' },
    { id: 'TICKET', nome: 'Ticket', desativado: true, icone: '<svg viewBox="0 0 48 48"><path d="M4 13h40v7a4 4 0 0 0 0 8v7H4v-7a4 4 0 0 0 0-8z" fill="#3aa856"/><path d="M17 16v16" stroke="#fff" stroke-width="2" stroke-dasharray="3 3"/><path d="M23 21h14M23 27h10" stroke="#fff" stroke-width="3"/></svg>' },
  ]

  var el = null // a tela aberta
  var passo, codigo, itens, cpf, meio, aviso, venda, notaDemorou, qr, tef, contagem, perguntar, impressoEm, relogio, vigia, renovacao, ultimoToque

  var h = function (t) { return Iza.fmt.html(t) }
  var real = function (v) { return 'R$ ' + Iza.fmt.real(v) }
  var centavos = function (v) { return Math.round(v * 100) / 100 }
  var total = function () { return centavos(itens.reduce(function (s, i) { return s + centavos(i.quantidade * i.preco) }, 0)) }
  var esperar = function (ms) { return new Promise(function (ok) { setTimeout(ok, ms) }) }

  // continua ligado se a página recarregar
  function ligado() {
    try { return localStorage.getItem(LIGADO) === 'S' } catch (e) { return false }
  }

  function desligar() {
    try { localStorage.removeItem(LIGADO) } catch (e) { /* sem armazenamento */ }
  }

  function zerar() {
    clearInterval(relogio)
    passo = 'inicio'
    codigo = new Ext.data.identifier.Uuid().generate()
    itens = []
    cpf = ''
    meio = null
    aviso = ''
    venda = null
    notaDemorou = false
    qr = ''
    tef = null
    desenhar()
  }

  function abrir() {
    if (el)
      return
    el = document.createElement('div')
    el.className = 'aa'
    // a área de trabalho, atrás, não recebe toque nem teclado
    Array.prototype.forEach.call(document.body.children, function (x) { x.inert = true })
    document.body.appendChild(el)
    el.addEventListener('click', clique)
    el.addEventListener('submit', acessar)
    document.addEventListener('keydown', tecla, true)
    try { localStorage.setItem(LIGADO, 'S') } catch (e) { /* sem armazenamento */ }
    ultimoToque = Date.now()
    vigia = setInterval(vigiar, 1000)
    renovacao = setInterval(renovar, RENOVAR)
    renovar()
    zerar()
  }

  // o cliente desistiu sem levar nada: a tela volta às boas-vindas
  function vigiar() {
    if ((passo === 'acessar' || (passo === 'venda' && !itens.length)) && Date.now() - ultimoToque > SEM_USO * 1000)
      zerar()
  }

  // a sessão não pode vencer no meio do dia
  function renovar() {
    var antes = Iza.sessao.atual()
    if (!antes)
      return
    Iza.api.post('/acessos/renovacao', {}).then(function (resposta) {
      var agora = Iza.sessao.atual()
      if (el && resposta.success && agora && agora.token === antes.token)
        Iza.sessao.entrar(resposta.body)
    })
  }

  // ─── sair daqui: usuário e senha de alguém da loja, que passa a ser quem está no sistema ───
  function acessar(e) {
    e.preventDefault()
    var usuario = el.querySelector('#aa-usuario').value.trim()
    var senha = el.querySelector('#aa-senha').value
    if (!usuario || !senha)
      return
    ultimoToque = Date.now()
    el.querySelector('.aa-pagar').disabled = true
    Iza.api.post('/acessos/login', { usuario: usuario, senha: senha }).then(function (resposta) {
      if (!el || passo !== 'acessar')
        return
      if (!resposta.success) {
        aviso = resposta.status.message || 'Usuário ou senha inválidos.'
        desenhar()
        el.querySelector('#aa-usuario').value = usuario
        return el.querySelector('#aa-senha').focus()
      }
      desligar()
      Iza.sessao.entrar(resposta.body)
      window.location.reload()
    })
  }

  function fechar() {
    clearInterval(relogio)
    clearInterval(vigia)
    clearInterval(renovacao)
    document.removeEventListener('keydown', tecla, true)
    el.remove()
    el = null
    Array.prototype.forEach.call(document.body.children, function (x) { x.inert = false })
  }

  // ─── o leitor de código de barras digita os números e um Enter, com ou sem o campo em foco ───
  function tecla(e) {
    if (!el)
      return
    ultimoToque = Date.now()
    if (passo === 'cpf')
      return teclaCpf(e)
    // nas boas-vindas, passar o primeiro produto já começa a compra
    if (passo === 'inicio' && !e.ctrlKey && !e.altKey && (e.key.length === 1 || e.key === 'Enter') && !e.target.closest('[data-acao]')) {
      passo = 'venda'
      desenhar()
    }
    if (passo !== 'venda')
      return
    var campo = el.querySelector('#aa-codigo')
    if (document.activeElement !== campo && e.key.length === 1 && !e.ctrlKey && !e.altKey)
      campo.focus()
    if (e.key === 'Enter') {
      e.preventDefault()
      var lido = campo.value.trim().toUpperCase()
      campo.value = ''
      if (lido)
        passar(lido)
    }
  }

  function passar(sku) {
    var desta = codigo
    return Iza.api.get('/produtos', { termo: sku }).then(function (resposta) {
      // a tela mudou enquanto buscava
      if (!el || codigo !== desta || passo !== 'venda')
        return
      var p = resposta.success && Ext.Array.findBy(resposta.body || [], function (x) { return x.sku === sku })
      if (!resposta.success && resposta.status.code !== 204)
        aviso = resposta.status.message || 'Não foi possível consultar o produto.'
      else if (!p)
        aviso = 'Produto não encontrado: ' + sku
      else if (!p.habilitado || p.pendencias.length || FRACIONADAS.indexOf(p.unidade) >= 0)
        aviso = p.nome + ' ainda não pode ser vendido aqui. Chame um atendente.'
      else {
        aviso = ''
        var item = Ext.Array.findBy(itens, function (i) { return i.produto === p.id })
        if (item)
          item.quantidade++
        else
          itens.push({ produto: p.id, nome: p.nome, preco: p.preco, quantidade: 1 })
      }
      desenhar()
    })
  }

  // ─── o CPF: pelo teclado da tela ou pelo de verdade ───
  var cpfValido = function (d) {
    if (!/^\d{11}$/.test(d) || /^(\d)\1+$/.test(d))
      return false
    return [9, 10].every(function (n) {
      var soma = 0
      for (var i = 0; i < n; i++)
        soma += Number(d[i]) * (n + 1 - i)
      return (soma * 10 % 11) % 10 === Number(d[n])
    })
  }

  function digitarCpf(d) {
    cpf = d === 'apagar' ? cpf.slice(0, -1) : (cpf + d).slice(0, 11)
    aviso = cpf.length === 11 && !cpfValido(cpf) ? 'CPF inválido: confira os números' : ''
    desenhar()
  }

  function teclaCpf(e) {
    if (/^\d$/.test(e.key))
      digitarCpf(e.key)
    else if (e.key === 'Backspace')
      digitarCpf('apagar')
    else if (e.key === 'Enter' && cpfValido(cpf)) {
      passo = 'pagar'
      desenhar()
    }
    else
      return
    e.preventDefault()
  }

  // ─── os toques ───
  function clique(e) {
    ultimoToque = Date.now()
    var alvo = e.target.closest('[data-acao]')
    if (!alvo || alvo.disabled)
      return
    var acao = alvo.getAttribute('data-acao')
    var item = itens[Number(alvo.getAttribute('data-i'))]
    if (acao === 'mais' && item.quantidade < 999)
      item.quantidade++
    else if (acao === 'menos') {
      item.quantidade--
      if (!item.quantidade)
        itens.splice(itens.indexOf(item), 1)
    }
    else if (acao === 'cancelar')
      return zerar()
    else if (acao === 'comecar' || acao === 'voltar')
      passo = 'venda'
    else if (acao === 'cpf')
      passo = 'cpf'
    else if (acao === 'digito')
      return digitarCpf(alvo.getAttribute('data-d'))
    else if (acao === 'com-cpf')
      passo = 'pagar'
    else if (acao === 'sem-cpf') {
      cpf = ''
      passo = 'pagar'
    }
    else if (acao === 'acessar')
      passo = 'acessar'
    else if (acao === 'meio')
      return pagar(alvo.getAttribute('data-meio'))
    else if (acao === 'imprimir' || acao === 'nao-imprimir') {
      if (acao === 'imprimir')
        imprimir()
      // o botão Imprimir continua na tela, com tempo para mudar de ideia
      perguntar = false
      contagem = Math.max(contagem, FIM)
    }
    else if (acao === 'nova' || acao === 'inicio')
      return zerar()
    aviso = ''
    desenhar()
  }

  // ─── pagamento, venda e nota ───
  function pagar(escolhido) {
    if (passo !== 'pagar')
      return
    meio = Ext.Array.findBy(MEIOS, function (m) { return m.id === escolhido })
    passo = 'aguardando'
    desenhar()
    tef = null
    var desta = codigo
    Iza.api.post('/tef', { meio: meio.id, valor: total() }).then(function (resposta) {
      if (!el || codigo !== desta)
        return
      if (!resposta.success)
        return naoPagou(resposta.status.message)
      tef = resposta.body
      desenhar()
      if (tef.status === 'SIMULADO')
        return esperar(PAGAMENTO_SIMULADO).then(concluir)
      acompanhar(desta)
    })
  }

  // o cliente está na maquininha: sem prazo, até ela responder
  function acompanhar(desta) {
    esperar(CONSULTA_PAGAMENTO).then(function () { return Iza.api.get('/tef/' + tef.id) }).then(function (resposta) {
      if (!el || codigo !== desta)
        return
      // sem resposta do servidor: continua perguntando
      if (!resposta.success || resposta.body.status === 'EN')
        return acompanhar(desta)
      ultimoToque = Date.now()
      if (resposta.body.status === 'AP')
        return concluir()
      naoPagou(resposta.body.mensagem)
    })
  }

  function naoPagou(motivo) {
    passo = 'pagar'
    aviso = 'Pagamento não aprovado' + (motivo ? ': ' + motivo : '') + '. Tente de novo ou escolha outra forma.'
    desenhar()
  }

  function concluir() {
    if (!el)
      return
    passo = 'concluindo'
    desenhar()
    var dados = {
      codigo: codigo, cpf: cpf || null, total: total(), pagamentos: [{ meio: meio.id, valor: total(), tef: tef && tef.id }],
      itens: itens.map(function (i) { return { produto: i.produto, quantidade: i.quantidade } }),
    }
    Iza.api.post('/vendas', dados).then(function (resposta) {
      // o mesmo codigo nunca grava duas vendas: repetir é seguro quando a resposta se perdeu
      return resposta.success || resposta.status.code ? resposta : esperar(1500).then(function () { return Iza.api.post('/vendas', dados) })
    }).then(function (resposta) {
      if (!el)
        return
      if (!resposta.success) {
        passo = 'pagar'
        aviso = ((resposta.status && resposta.status.message) || 'Não foi possível concluir a venda. Chame um atendente.') + (tef && tef.id ? ' O pagamento será desfeito.' : '')
        return desenhar()
      }
      venda = resposta.body
      var emissao = Iza.api.post('/vendas/' + venda.id + '/nota', {})
      Promise.race([emissao, esperar(ESPERA_NOTA)]).then(function (r) {
        if (!el)
          return
        if (r && r.success)
          venda = r.body
        else
          notaDemorou = true
        fim()
      })
    })
  }

  function notaAutorizada() { return !notaDemorou && !!venda.nota && venda.nota.status === 'AU' }

  // só quando o cliente pede: a NFC-e ou, sem ela, o cupom não fiscal. Uma falha aqui não para o autoatendimento
  // (reimprime em Vendas › Ver venda)
  function imprimir() {
    // dois toques seguidos: um papel só
    if (Date.now() - impressoEm < 3000)
      return
    impressoEm = Date.now()
    try {
      if (!notaAutorizada())
        return Iza.danfce.imprimirVenda(venda)
      Iza.danfce.imprimir(venda.id).catch(function (e) { console.error('NFC-e não impressa', e) })
    } catch (e) {
      console.error('cupom não impresso', e)
    }
  }

  // a venda e a nota já estão concluídas: aqui só se escolhe o papel. Sem resposta, a contagem recomeça sem imprimir
  function fim() {
    passo = 'fim'
    perguntar = true
    impressoEm = 0
    var autorizada = notaAutorizada()
    contagem = autorizada ? FIM_COM_NOTA : FIM
    desenhar()
    // a nota também na tela, pelo QR Code
    var desta = codigo
    if (autorizada)
      Iza.danfce.qr(venda.id).then(function (svg) {
        if (el && codigo === desta && passo === 'fim') {
          qr = svg
          desenhar()
        }
      }).catch(function () { /* fica a chave na tela */ })
    relogio = setInterval(function () {
      contagem--
      if (contagem <= 0)
        return zerar()
      var c = el && el.querySelector('#aa-contagem')
      if (c)
        c.textContent = contagem
    }, 1000)
  }

  // ─── as telas ───
  function desenhar() {
    if (!el)
      return
    var s = Iza.sessao.atual()
    // a sessão expirou: sai da frente do aviso (e do login)
    if (!s) {
      fechar()
      return Iza.sessao.expirou()
    }
    // o leitor pode estar no meio do próximo código: o que já foi digitado continua no campo
    var antes = el.querySelector('#aa-codigo')
    var digitado = antes ? antes.value : ''
    var loja = h(Iza.LOJA)
    el.innerHTML = passo === 'inicio' ? TELAS.inicio(loja) : '<div class="aa-topo"><b>' + loja + '</b></div><div class="aa-corpo">' + TELAS[passo]() + '</div>'
    var campo = el.querySelector('#aa-codigo')
    if (campo) {
      campo.value = digitado
      campo.focus()
    }
    if (passo === 'acessar')
      el.querySelector('#aa-usuario').focus()
    var lista = el.querySelector('.aa-itens')
    if (lista)
      lista.scrollTop = lista.scrollHeight
  }

  var avisoHtml = function () { return aviso ? '<div class="aa-aviso">' + h(aviso) + '</div>' : '' }
  var girando = function (titulo, texto) {
    return '<div class="aa-centro"><div class="aa-giro"></div><h1>' + titulo + '</h1><p>' + texto + '</p></div>'
  }

  var TELAS = {
    // a imagem ocupa a tela toda; o texto fica na faixa de baixo, para funcionar com qualquer uma
    inicio: function (loja) {
      return '<div class="aa-inicio" data-acao="comecar"><div class="aa-faixa"><div><h1>Bem-vindo!</h1><p>' + loja + '</p></div>'
        + '<button type="button" class="aa-pagar" data-acao="comecar">Toque para começar</button></div>'
        + '<button type="button" class="aa-acessar" data-acao="acessar">Acessar</button></div>'
    },
    acessar: function () {
      return '<form class="aa-centro aa-form" autocomplete="off"><h1>Acesso da loja</h1>' + avisoHtml()
        + '<input id="aa-usuario" class="aa-codigo" placeholder="Usuário" autocapitalize="none" spellcheck="false" autocomplete="off" autofocus>'
        + '<input id="aa-senha" class="aa-codigo" type="password" placeholder="Senha" autocomplete="off">'
        + '<button type="submit" class="aa-pagar">Entrar</button><button type="button" class="aa-leve" data-acao="inicio">Voltar</button></form>'
    },
    cpf: function () {
      var d = cpf.padEnd(11, '_')
      var tecla = function (t, texto) { return '<button type="button" data-acao="digito" data-d="' + t + '"' + (texto ? ' aria-label="Apagar"' : '') + '>' + (texto || t) + '</button>' }
      return '<div class="aa-centro"><h1>CPF na nota?</h1><div class="aa-cpf"><div class="aa-teclado"><div class="aa-visor">'
        + d.slice(0, 3) + '.' + d.slice(3, 6) + '.' + d.slice(6, 9) + '-' + d.slice(9) + '</div>'
        + [1, 2, 3, 4, 5, 6, 7, 8, 9].map(function (n) { return tecla(n) }).join('') + '<span></span>' + tecla(0) + tecla('apagar', '⌫')
        + '</div><div class="aa-opcoes">' + avisoHtml()
        + '<button type="button" class="aa-pagar" data-acao="com-cpf"' + (cpfValido(cpf) ? '' : ' disabled') + '>Usar este CPF</button>'
        + '<button type="button" class="aa-pagar aa-sem" data-acao="sem-cpf">Sem CPF</button>'
        + '<button type="button" class="aa-leve" data-acao="voltar">Voltar para os produtos</button></div></div></div>'
    },
    venda: function () {
      return '<div class="aa-esq">'
        + '<input id="aa-codigo" class="aa-codigo" placeholder="Passe o código de barras do produto" autocomplete="off" inputmode="numeric" maxlength="60">'
        + avisoHtml()
        + (itens.length
          ? '<div class="aa-itens">' + itens.map(function (i, n) {
            return '<div class="aa-item"><div class="aa-nome">' + h(i.nome) + '<small>' + real(i.preco) + ' cada</small></div>'
              + '<button type="button" data-acao="menos" data-i="' + n + '" aria-label="Tirar um">−</button><b class="aa-qtd">' + i.quantidade + '</b>'
              + '<button type="button" data-acao="mais" data-i="' + n + '" aria-label="Mais um">+</button>'
              + '<b class="aa-valor">' + real(centavos(i.quantidade * i.preco)) + '</b></div>'
          }).join('') + '</div>'
          : '<div class="aa-vazio">Seus produtos aparecem aqui</div>')
        + '</div><div class="aa-dir"><div class="aa-total"><span>Total</span><b>' + real(total()) + '</b><small>'
        + itens.reduce(function (s, i) { return s + i.quantidade }, 0) + ' item(ns)</small></div>'
        + '<button type="button" class="aa-pagar" data-acao="cpf"' + (itens.length ? '' : ' disabled') + '>Pagar</button>'
        + '<button type="button" class="aa-leve" data-acao="cancelar"' + (itens.length ? '' : ' disabled') + '>Cancelar compra</button></div>'
    },
    pagar: function () {
      return '<div class="aa-centro"><h1>Como você quer pagar?</h1><div class="aa-grande">' + real(total()) + '</div>' + avisoHtml()
        + '<div class="aa-meios">' + MEIOS.map(function (m) {
          return '<button type="button" data-acao="meio" data-meio="' + m.id + '"' + (m.desativado ? ' disabled' : '') + '>' + m.icone + '<b>' + m.nome + '</b></button>'
        }).join('') + '</div><button type="button" class="aa-leve" data-acao="voltar">Voltar para os produtos</button></div>'
    },
    aguardando: function () { return girando('Aguardando o pagamento', meio.nome + ' · <b>' + real(total()) + '</b><br><small>' + (!tef ? 'Preparando...' : tef.id ? 'Siga as instruções na maquininha' : 'pagamento simulado') + '</small>') },
    concluindo: function () { return girando('Pagamento aprovado', 'Emitindo a sua nota...') },
    fim: function () {
      var n = venda.nota || {}
      var ok = notaAutorizada()
      return '<div class="aa-centro">' + (qr ? '' : '<div class="aa-ok">✓</div>') + '<h1>Compra concluída</h1><p>' + h(meio.nome) + ' · <b>' + real(venda.total) + '</b></p>'
        + '<div class="aa-nota' + (ok ? '' : ' aa-nota-pendente') + '">'
        + (ok
          ? (qr ? '<div class="aa-qr">' + qr + '</div><small>Aponte a câmera para ver a sua nota</small>' : '') + '<b>NFC-e nº ' + n.numero + ' · série ' + h(n.serie) + ' · autorizada</b>'
            + '<span class="aa-chave">' + h(n.chave).replace(/(\d{4})(?=\d)/g, '$1 ') + '</span>'
            + (n.ambiente === 'H' ? '<small>Homologação: sem valor fiscal</small>' : '')
          : '<b>A sua nota será emitida em seguida</b><small>' + (notaDemorou ? 'A SEFAZ está demorando a responder' : h(n.motivo)) + '</small>')
        + '</div><div class="aa-fim">'
        + (perguntar
          ? '<b>Quer imprimir ' + (ok ? 'a nota' : 'o cupom') + '?</b><button type="button" class="aa-pagar aa-nova" data-acao="imprimir">Sim, imprimir</button>'
            + '<button type="button" class="aa-pagar aa-nova aa-sem" data-acao="nao-imprimir">Não (<span id="aa-contagem">' + contagem + '</span>)</button>'
          : '<button type="button" class="aa-pagar aa-nova aa-sem" data-acao="imprimir">Imprimir</button>'
            + '<button type="button" class="aa-pagar aa-nova" data-acao="nova">Nova compra (<span id="aa-contagem">' + contagem + '</span>)</button>')
        + '</div></div>'
    },
  }

  Iza.desktop.registrar('pdv', abrir)
  return { abrir: abrir, ligado: ligado, desligar: desligar }
})()

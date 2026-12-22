// Comercialização › Autoatendimento (núcleo novo): a tela cheia em que o próprio cliente compra. Um passo de cada vez:
//   venda      passa o código de barras; vê os itens e o total
//   pagar      escolhe Pix, Débito, Crédito ou Ticket
//   aguardando o pagamento (simulado: 3 segundos e aprova, até o TEF entrar)
//   concluindo grava a venda (baixa o saldo) e emite a NFC-e
//   fim        a nota na tela por alguns segundos e zera para o próximo cliente
// A nota nunca prende o cliente: se demorar ou falhar, a venda vale e a nota se resolve em Vendas
window.Iza = window.Iza || {}

Iza.pdv = (function () {
  var PAGAMENTO_SIMULADO = 3000 // ms
  var ESPERA_NOTA = 20000 // ms: passou disso, o cliente é liberado (a emissão continua no servidor)
  var FIM = 12 // segundos na tela final
  var FIM_COM_NOTA = 30 // com o QR Code na tela: dá tempo de abrir a câmera
  var FRACIONADAS = ['KG', 'G', 'GR', 'L', 'LT', 'ML', 'M']
  var MEIOS = [
    { id: 'PIX', nome: 'Pix', icone: '<svg viewBox="0 0 48 48"><path d="M24 5l19 19-19 19L5 24z" fill="#32bcad"/><path d="M24 14l10 10-10 10-10-10z" fill="#fff"/></svg>' },
    { id: 'DEBITO', nome: 'Débito', icone: '<svg viewBox="0 0 48 48"><rect x="4" y="10" width="40" height="28" rx="4" fill="#3d7bd9"/><rect x="4" y="16" width="40" height="6" fill="#1d3f78"/><rect x="9" y="29" width="12" height="4" rx="1" fill="#fff"/></svg>' },
    { id: 'CREDITO', nome: 'Crédito', icone: '<svg viewBox="0 0 48 48"><rect x="4" y="10" width="40" height="28" rx="4" fill="#e9a13b"/><rect x="4" y="16" width="40" height="6" fill="#7a4a1f"/><rect x="9" y="29" width="12" height="4" rx="1" fill="#fff"/></svg>' },
    { id: 'TICKET', nome: 'Ticket', icone: '<svg viewBox="0 0 48 48"><path d="M4 13h40v7a4 4 0 0 0 0 8v7H4v-7a4 4 0 0 0 0-8z" fill="#3aa856"/><path d="M17 16v16" stroke="#fff" stroke-width="2" stroke-dasharray="3 3"/><path d="M23 21h14M23 27h10" stroke="#fff" stroke-width="3"/></svg>' },
  ]

  var el = null // a tela aberta
  var passo, codigo, itens, meio, aviso, venda, notaDemorou, qr, contagem, relogio

  var h = function (t) { return Iza.fmt.html(t) }
  var real = function (v) { return 'R$ ' + Iza.fmt.real(v) }
  var centavos = function (v) { return Math.round(v * 100) / 100 }
  var total = function () { return centavos(itens.reduce(function (s, i) { return s + centavos(i.quantidade * i.preco) }, 0)) }
  var esperar = function (ms) { return new Promise(function (ok) { setTimeout(ok, ms) }) }

  function zerar() {
    clearInterval(relogio)
    passo = 'venda'
    codigo = new Ext.data.identifier.Uuid().generate()
    itens = []
    meio = null
    aviso = ''
    venda = null
    notaDemorou = false
    qr = ''
    desenhar()
  }

  function abrir() {
    if (el)
      return
    el = document.createElement('div')
    el.className = 'aa'
    document.body.appendChild(el)
    el.addEventListener('click', clique)
    document.addEventListener('keydown', tecla, true)
    zerar()
  }

  function fechar() {
    clearInterval(relogio)
    document.removeEventListener('keydown', tecla, true)
    el.remove()
    el = null
  }

  // ─── o leitor de código de barras digita os números e um Enter, com ou sem o campo em foco ───
  function tecla(e) {
    if (!el || passo !== 'venda' || Ext.Msg.isVisible())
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
      else if (p.pendencias.length || FRACIONADAS.indexOf(p.unidade) >= 0)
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

  // ─── os toques ───
  function clique(e) {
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
    else if (acao === 'pagar')
      passo = 'pagar'
    else if (acao === 'voltar')
      passo = 'venda'
    else if (acao === 'meio')
      return pagar(alvo.getAttribute('data-meio'))
    else if (acao === 'nova')
      return zerar()
    else if (acao === 'fechar')
      return fechar()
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
    // SIMULADO: aqui entra a maquininha (TEF)
    esperar(PAGAMENTO_SIMULADO).then(concluir)
  }

  function concluir() {
    if (!el)
      return
    passo = 'concluindo'
    desenhar()
    var dados = {
      codigo: codigo, total: total(), pagamentos: [{ meio: meio.id, valor: total() }],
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
        aviso = (resposta.status && resposta.status.message) || 'Não foi possível concluir a venda. Chame um atendente.'
        return desenhar()
      }
      venda = resposta.body
      imprimir('cupom', venda)
      var emissao = Iza.api.post('/vendas/' + venda.id + '/nota', {})
      Promise.race([emissao, esperar(ESPERA_NOTA)]).then(function (r) {
        if (!el)
          return
        if (r && r.success) {
          venda = r.body
          if (venda.nota.status === 'AU')
            imprimir('nfce', venda)
        }
        else
          notaDemorou = true
        fim()
      })
    })
  }

  // ainda sem impressora: aqui saem o cupom não fiscal e a NFC-e
  function imprimir() { /* tipo ('cupom' ou 'nfce'), venda */ }

  function fim() {
    passo = 'fim'
    var autorizada = !notaDemorou && venda.nota && venda.nota.status === 'AU'
    contagem = autorizada ? FIM_COM_NOTA : FIM
    desenhar()
    // sem impressora, o cliente leva a nota pelo QR Code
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
    if (!s)
      return fechar()
    // o leitor pode estar no meio do próximo código: o que já foi digitado continua no campo
    var antes = el.querySelector('#aa-codigo')
    var digitado = antes ? antes.value : ''
    el.innerHTML = '<div class="aa-topo"><b>' + h(s.empresa ? s.empresa.nome : 'Simples PDV') + '</b>'
      + (passo === 'venda' ? '<button type="button" class="aa-fechar" data-acao="fechar" title="Fechar o autoatendimento">×</button>' : '') + '</div>'
      + '<div class="aa-corpo">' + TELAS[passo]() + '</div>'
    var campo = el.querySelector('#aa-codigo')
    if (campo) {
      campo.value = digitado
      campo.focus()
    }
    var lista = el.querySelector('.aa-itens')
    if (lista)
      lista.scrollTop = lista.scrollHeight
  }

  var avisoHtml = function () { return aviso ? '<div class="aa-aviso">' + h(aviso) + '</div>' : '' }
  var girando = function (titulo, texto) {
    return '<div class="aa-centro"><div class="aa-giro"></div><h1>' + titulo + '</h1><p>' + texto + '</p></div>'
  }

  var TELAS = {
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
        + '<button type="button" class="aa-pagar" data-acao="pagar"' + (itens.length ? '' : ' disabled') + '>Pagar</button>'
        + '<button type="button" class="aa-leve" data-acao="cancelar"' + (itens.length ? '' : ' disabled') + '>Cancelar compra</button></div>'
    },
    pagar: function () {
      return '<div class="aa-centro"><h1>Como você quer pagar?</h1><div class="aa-grande">' + real(total()) + '</div>' + avisoHtml()
        + '<div class="aa-meios">' + MEIOS.map(function (m) {
          return '<button type="button" data-acao="meio" data-meio="' + m.id + '">' + m.icone + '<b>' + m.nome + '</b></button>'
        }).join('') + '</div><button type="button" class="aa-leve" data-acao="voltar">Voltar para os produtos</button></div>'
    },
    aguardando: function () { return girando('Aguardando o pagamento', meio.nome + ' · <b>' + real(total()) + '</b><br><small>pagamento simulado</small>') },
    concluindo: function () { return girando('Pagamento aprovado', 'Emitindo a sua nota...') },
    fim: function () {
      var n = venda.nota || {}
      var ok = !notaDemorou && n.status === 'AU'
      return '<div class="aa-centro">' + (qr ? '' : '<div class="aa-ok">✓</div>') + '<h1>Compra concluída</h1><p>' + h(meio.nome) + ' · <b>' + real(venda.total) + '</b></p>'
        + '<div class="aa-nota' + (ok ? '' : ' aa-nota-pendente') + '">'
        + (ok
          ? (qr ? '<div class="aa-qr">' + qr + '</div><small>Aponte a câmera para ver a sua nota</small>' : '') + '<b>NFC-e nº ' + n.numero + ' · série ' + h(n.serie) + ' · autorizada</b>'
            + '<span class="aa-chave">' + h(n.chave).replace(/(\d{4})(?=\d)/g, '$1 ') + '</span>'
            + (n.ambiente === 'H' ? '<small>Homologação: sem valor fiscal</small>' : '')
          : '<b>A sua nota será emitida em seguida</b><small>' + (notaDemorou ? 'A SEFAZ está demorando a responder' : h(n.motivo)) + '</small>')
        + '</div><button type="button" class="aa-pagar aa-nova" data-acao="nova">Nova compra (<span id="aa-contagem">' + contagem + '</span>)</button></div>'
    },
  }

  Iza.desktop.registrar('pdv', abrir)
  return { abrir: abrir }
})()

// DANFCE (o cupom da NFC-e) para a impressora térmica de 80 mm, montado a partir do XML autorizado (nfeProc) que a API
// guarda: o que vai no papel é exatamente o que a SEFAZ autorizou. Leiaute do Manual do DANFE NFC-e: emitente, itens,
// totais, pagamento, consulta pela chave, consumidor, número/série/protocolo e o QR Code.
// Impressão pelo navegador (iframe escondido + window.print). Pelo atalho do Simples PDV (cliente.bat, com
// --kiosk-printing) sai direto na impressora PADRÃO do Windows, sem a janela de impressão.
//   Iza.danfce.imprimir(operacao)   operacao = id da venda (o XML autorizado vem de /operacoes/{id}/nfce/xml)
//   Iza.danfce.ver(operacao, numero) o cupom num modal, com o botão Reimprimir (Movimentações)
window.Iza = window.Iza || {}

Iza.danfce = (function () {
  var PAGAMENTOS = { '01': 'Dinheiro', '02': 'Cheque', '03': 'Cartão de Crédito', '04': 'Cartão de Débito', '05': 'Crédito Loja', '15': 'Boleto', '17': 'PIX', '99': 'Outros' }

  function html(t) { return Iza.fmt.html(t == null ? '' : t) }
  function real(v) { return Iza.fmt.real(Number(v) || 0) }
  // dhEmi/dhRecbto (2026-12-16T15:30:00-03:00) -> 16/12/2026 15:30:00
  function dataHora(iso) { return iso ? iso.slice(8, 10) + '/' + iso.slice(5, 7) + '/' + iso.slice(0, 4) + ' ' + iso.slice(11, 19) : '' }
  function cnpj(d) { d = (d || '').replace(/\D/g, ''); return d.length === 14 ? d.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, '$1.$2.$3/$4-$5') : d }
  function cpf(d) { d = (d || '').replace(/\D/g, ''); return d.length === 11 ? d.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, '$1.$2.$3-$4') : d }

  // o texto da primeira tag com esse nome (dentro de "em", se dado)
  function tag(em, nome) {
    var e = em && em.getElementsByTagName(nome)[0]
    return e ? e.textContent.trim() : ''
  }

  // QR Code em SVG (nítido em qualquer impressora), pela biblioteca qrcode-generator (index.html)
  function qrSvg(texto) {
    var qr = qrcode(0, 'M')
    qr.addData(texto)
    qr.make()
    return qr.createSvgTag({ cellSize: 4, margin: 0, scalable: true })
  }

  function montar(xml) {
    var doc = new DOMParser().parseFromString(xml, 'application/xml')
    var emit = doc.getElementsByTagName('emit')[0]
    var ender = emit.getElementsByTagName('enderEmit')[0]
    var ide = doc.getElementsByTagName('ide')[0]
    var tot = doc.getElementsByTagName('ICMSTot')[0]
    var dest = doc.getElementsByTagName('dest')[0]
    var prot = doc.getElementsByTagName('infProt')[0]
    var homologacao = tag(ide, 'tpAmb') === '2'
    var itens = Array.prototype.slice.call(doc.getElementsByTagName('det'))
    var pags = Array.prototype.slice.call(doc.getElementsByTagName('detPag'))
    var chave = tag(prot, 'chNFe') || (doc.getElementsByTagName('infNFe')[0].getAttribute('Id') || '').replace(/^NFe/, '')
    var vDesc = Number(tag(tot, 'vDesc')) || 0
    var vOutro = Number(tag(tot, 'vOutro')) || 0
    var troco = Number(tag(doc, 'vTroco')) || 0

    var linhasItens = itens.map(function (det) {
      var p = det.getElementsByTagName('prod')[0]
      var un = tag(p, 'uCom')
      return '<tr><td colspan="5" class="desc">' + html(tag(p, 'cProd')) + ' ' + html(tag(p, 'xProd')) + '</td></tr>'
        + '<tr><td></td><td class="n">' + Iza.fmt.quantidade(Number(tag(p, 'qCom'))) + '</td><td>' + html(un) + '</td>'
        + '<td class="n">x ' + real(tag(p, 'vUnCom')) + '</td><td class="n">' + real(tag(p, 'vProd')) + '</td></tr>'
    }).join('')
    var linhasPag = pags.map(function (p) {
      return '<div class="linha"><span>' + html(PAGAMENTOS[tag(p, 'tPag')] || 'Outros') + '</span><span>' + real(tag(p, 'vPag')) + '</span></div>'
    }).join('')
    var consumidor = tag(dest, 'CPF') ? 'CONSUMIDOR CPF: ' + cpf(tag(dest, 'CPF'))
      : tag(dest, 'CNPJ') ? 'CONSUMIDOR CNPJ: ' + cnpj(tag(dest, 'CNPJ')) : 'CONSUMIDOR NÃO IDENTIFICADO'
    var endereco = [tag(ender, 'xLgr') + ', ' + tag(ender, 'nro'), tag(ender, 'xBairro'), tag(ender, 'xMun') + ' - ' + tag(ender, 'UF')].join(', ')

    return '<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><title>NFC-e ' + html(tag(ide, 'nNF')) + '</title><style>'
      + '@page { size: 80mm auto; margin: 0; } * { box-sizing: border-box; }'
      + 'body { width: 72mm; margin: 0 auto; padding: 3mm 0 6mm; font: 11px/1.3 monospace; color: #000; }'
      + '.c { text-align: center; } .b { font-weight: bold; } hr { border: 0; border-top: 1px dashed #000; margin: 5px 0; }'
      + 'table { width: 100%; border-collapse: collapse; } td, th { padding: 0 0 0 4px; vertical-align: top; } td:first-child, th:first-child { padding-left: 0; } .n { text-align: right; white-space: nowrap; }'
      + '.desc { padding-top: 2px; overflow-wrap: anywhere; } th { font-weight: normal; text-align: left; border-bottom: 1px dashed #000; }'
      + '.linha { display: flex; justify-content: space-between; gap: 6px; } .grande { font-size: 13px; font-weight: bold; }'
      + '.chave { font-size: 11px; letter-spacing: .3px; word-spacing: 2px; } .qr { width: 32mm; height: 32mm; margin: 4px auto; } .qr svg { width: 100%; height: 100%; }'
      + '.aviso { font-weight: bold; text-align: center; border: 1px solid #000; padding: 3px; margin: 4px 0; }'
      + '</style></head><body>'
      // I - emitente
      + '<div class="c"><div class="b">' + html(tag(emit, 'xFant') || tag(emit, 'xNome')) + '</div>'
      + '<div>' + html(tag(emit, 'xNome')) + '</div>'
      + '<div>CNPJ: ' + cnpj(tag(emit, 'CNPJ')) + (tag(emit, 'IE') ? '  IE: ' + html(tag(emit, 'IE')) : '') + '</div>'
      + '<div>' + html(endereco) + '</div></div>'
      + '<hr><div class="c b">DANFE NFC-e - Documento Auxiliar da<br>Nota Fiscal de Consumidor Eletrônica</div>'
      + (homologacao ? '<div class="aviso">EMITIDA EM AMBIENTE DE HOMOLOGAÇÃO<br>SEM VALOR FISCAL</div>' : '')
      // II - itens
      + '<hr><table><tr><th>Cód</th><th class="n">Qtde</th><th>UN</th><th class="n">Vl Unit</th><th class="n">Vl Total</th></tr>' + linhasItens + '</table>'
      // III - totais e pagamento
      + '<hr><div class="linha"><span>Qtde. total de itens</span><span>' + itens.length + '</span></div>'
      + '<div class="linha"><span>Valor total R$</span><span>' + real(tag(tot, 'vProd')) + '</span></div>'
      + (vDesc ? '<div class="linha"><span>Desconto R$</span><span>' + real(vDesc) + '</span></div>' : '')
      + (vOutro ? '<div class="linha"><span>Acréscimo R$</span><span>' + real(vOutro) + '</span></div>' : '')
      + '<div class="linha grande"><span>Valor a pagar R$</span><span>' + real(tag(tot, 'vNF')) + '</span></div>'
      + '<div class="linha b"><span>FORMA DE PAGAMENTO</span><span>VALOR PAGO R$</span></div>' + linhasPag
      + (troco ? '<div class="linha"><span>Troco R$</span><span>' + real(troco) + '</span></div>' : '')
      // VI - consulta pela chave
      + '<hr><div class="c">Consulte pela Chave de Acesso em<br>' + html(tag(doc, 'urlChave')) + '</div>'
      + '<div class="c chave">' + chave.replace(/(\d{4})(?=\d)/g, '$1 ') + '</div>'
      // VII - consumidor
      + '<hr><div class="c b">' + html(consumidor) + '</div>'
      // VIII - identificação e protocolo
      + '<hr><div class="c b">NFC-e nº ' + html(tag(ide, 'nNF')) + '  Série ' + html(tag(ide, 'serie')) + '  ' + dataHora(tag(ide, 'dhEmi')) + '</div>'
      + '<div class="c">Protocolo de autorização: ' + html(tag(prot, 'nProt')) + '</div>'
      + '<div class="c">Data de autorização: ' + dataHora(tag(prot, 'dhRecbto')) + '</div>'
      // IX - QR Code
      + '<div class="qr">' + qrSvg(tag(doc, 'qrCode')) + '</div>'
      + (homologacao ? '<div class="aviso">SEM VALOR FISCAL</div>' : '')
      + '</body></html>'
  }

  // imprime num iframe escondido (sem abrir aba) e o remove depois
  function enviar(conteudo) {
    var quadro = document.createElement('iframe')
    quadro.style.cssText = 'position:fixed;right:0;bottom:0;width:0;height:0;border:0;'
    quadro.onload = function () {
      quadro.contentWindow.focus()
      quadro.contentWindow.print()
      setTimeout(function () { quadro.remove() }, 1500)
    }
    quadro.srcdoc = conteudo
    document.body.appendChild(quadro)
  }

  // o XML autorizado da venda (pelo izapay-nfe); promessa com o texto
  function baixar(operacao) {
    return fetch(Iza.api.BASE + '/operacoes/' + operacao + '/nfce/xml', { headers: Iza.api.cabecalhos() }).then(function (r) {
      if (r.status === 401)
        Iza.sessao.expirou()
      if (!r.ok)
        throw new Error('O XML da NFC-e não foi encontrado')
      return r.text()
    }).then(function (xml) {
      if (xml.indexOf('<protNFe') < 0)
        throw new Error('Esta NFC-e ainda não está autorizada')
      return xml
    })
  }

  // o cupom num modal (do tamanho do papel), com Reimprimir
  function ver(operacao, numero) {
    var janela = Ext.create('Ext.window.Window', {
      title: 'NFC-e' + (numero ? ' nº ' + numero : ''),
      iconCls: 'iza-ico-janela',
      modal: true,
      width: 380,
      height: Math.min(720, Ext.getBody().getViewSize().height - 40),
      layout: 'fit',
      items: [{ xtype: 'component', itemId: 'cupom', autoEl: { tag: 'iframe', style: 'border:0;width:100%;height:100%;background:#fff' } }],
      buttons: [
        { text: 'Reimprimir', iconCls: 'iza-ico-imprimir', itemId: 'reimprimir', disabled: true, handler: function () { enviar(conteudo) } },
        { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { janela.destroy() } },
      ],
    })
    var conteudo = null
    janela.show()
    janela.setLoading('Buscando o cupom...')
    baixar(operacao).then(function (xml) {
      conteudo = montar(xml)
      if (janela.destroyed)
        return
      janela.setLoading(false)
      janela.down('#cupom').el.dom.srcdoc = conteudo
      janela.down('#reimprimir').enable()
    }).catch(function (e) {
      if (janela.destroyed)
        return
      janela.destroy()
      Ext.Msg.alert('NFC-e', Iza.fmt.html(e.message || 'Não foi possível buscar o cupom.'))
    })
  }

  // baixa o XML autorizado da venda e imprime; devolve uma promessa (true = mandou para a impressora)
  function imprimir(operacao) {
    return baixar(operacao).then(function (xml) {
      enviar(montar(xml))
      return true
    }).catch(function (e) {
      Ext.Msg.alert('Imprimir NFC-e', Iza.fmt.html(e.message || 'Não foi possível imprimir o cupom.') + '<br><br>Tente de novo pelo botão Imprimir.')
      return false
    })
  }

  return { imprimir: imprimir, ver: ver, montar: montar }
})()

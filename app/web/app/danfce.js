// Os papéis de 80 mm. DANFCE (o cupom da NFC-e) montado a partir do XML autorizado: o que a SEFAZ autorizou, só com o nome
// fixo da loja (Iza.LOJA) no alto; a razão social e o CNPJ do emitente são obrigatórios. E o cupom não fiscal da venda.
// Leiaute do Manual do DANFE NFC-e: emitente, itens, totais, pagamento, consulta pela chave, consumidor, protocolo e QR Code.
// Impressão pelo navegador (iframe escondido + print): pelo atalho "Simples PDV" (--kiosk-printing) sai direto na
// impressora PADRÃO do Windows, sem a janela de impressão
window.Iza = window.Iza || {}

Iza.danfce = (function () {
  var PAGAMENTOS = { '01': 'Dinheiro', '02': 'Cheque', '03': 'Cartão de Crédito', '04': 'Cartão de Débito', '05': 'Crédito Loja', '10': 'Vale Alimentação', '15': 'Boleto', '17': 'PIX', '99': 'Outros' }

  var MEIOS = { PIX: 'Pix', DEBITO: 'Débito', CREDITO: 'Crédito', TICKET: 'Ticket' }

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

  // a página do papel de 80 mm (a mesma do cupom não fiscal e da NFC-e)
  function pagina(titulo, corpo) {
    return '<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><title>' + html(titulo) + '</title><style>'
      + '@page { size: 80mm auto; margin: 0; } * { box-sizing: border-box; }'
      + 'body { width: 72mm; margin: 0 auto; padding: 3mm 0 6mm; font: 11px/1.3 monospace; color: #000; }'
      + '.c { text-align: center; } .b { font-weight: bold; } hr { border: 0; border-top: 1px dashed #000; margin: 5px 0; }'
      + 'table { width: 100%; border-collapse: collapse; } td, th { padding: 0 0 0 4px; vertical-align: top; } td:first-child, th:first-child { padding-left: 0; } .n { text-align: right; white-space: nowrap; }'
      + '.desc { padding-top: 2px; overflow-wrap: anywhere; } th { font-weight: normal; text-align: left; border-bottom: 1px dashed #000; }'
      + '.linha { display: flex; justify-content: space-between; gap: 6px; } .grande { font-size: 13px; font-weight: bold; }'
      + '.chave { font-size: 11px; letter-spacing: .3px; word-spacing: 2px; } .qr { width: 32mm; height: 32mm; margin: 4px auto; } .qr svg { width: 100%; height: 100%; }'
      + '.aviso { font-weight: bold; text-align: center; border: 1px solid #000; padding: 3px; margin: 4px 0; }'
      + '</style></head><body>' + corpo + '</body></html>'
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

    return pagina('NFC-e ' + tag(ide, 'nNF'), ''
      // I - emitente
      + '<div class="c"><div class="b">' + html(Iza.LOJA) + '</div>'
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
      + (homologacao ? '<div class="aviso">SEM VALOR FISCAL</div>' : ''))
  }

  // o cupom não fiscal, com os dados da própria venda
  function montarVenda(v) {
    return pagina('Venda ' + v.id, '<div class="c b">' + html(Iza.LOJA) + '</div>'
      + '<hr><div class="c b">CUPOM NÃO FISCAL</div><div class="c">Venda ' + v.id + '  ' + Iza.fmt.data(v.dia) + ' ' + String(v.hora || '').slice(0, 5) + '</div><hr><table>'
      + v.itens.map(function (i) {
        return '<tr><td colspan="2" class="desc">' + html(i.nome) + '</td></tr>'
          + '<tr><td>' + Iza.fmt.quantidade(i.quantidade) + ' x ' + real(i.preco) + '</td><td class="n">' + real(i.total) + '</td></tr>'
      }).join('')
      + '</table><hr><div class="linha grande"><span>Total R$</span><span>' + real(v.total) + '</span></div>'
      + v.pagamentos.map(function (p) { return '<div class="linha"><span>' + html(MEIOS[p.meio] || p.meio) + '</span><span>' + real(p.valor) + '</span></div>' }).join('')
      + '<hr><div class="c">Obrigado pela preferência!</div>')
  }

  // imprime num iframe escondido e o remove depois. Sem focus(): o foco fica no campo do leitor de código de barras
  function enviar(conteudo) {
    var quadro = document.createElement('iframe')
    quadro.style.cssText = 'position:fixed;right:0;bottom:0;width:0;height:0;border:0'
    quadro.onload = function () {
      quadro.contentWindow.print()
      setTimeout(function () { quadro.remove() }, 10000)
    }
    quadro.srcdoc = conteudo
    document.body.appendChild(quadro)
  }

  // o XML autorizado da venda (pelo izapay-nfe)
  function baixar(venda) {
    return fetch(Iza.api.BASE + '/vendas/' + venda + '/nota/xml', { headers: Iza.api.cabecalhos() }).then(function (r) {
      if (r.status === 401)
        Iza.sessao.expirou()
      if (!r.ok)
        throw new Error('Não foi possível buscar o cupom da nota')
      return r.text()
    }).then(function (xml) {
      if (xml.indexOf('<protNFe') < 0)
        throw new Error('Esta nota ainda não está autorizada')
      return xml
    })
  }

  return {
    // o cupom inteiro (uma página HTML, para um iframe)
    cupom: function (venda) { return baixar(venda).then(montar) },
    // a NFC-e autorizada no papel (promessa)
    imprimir: function (venda) { return baixar(venda).then(montar).then(enviar) },
    // o cupom não fiscal no papel (a venda inteira, como a API devolve)
    imprimirVenda: function (venda) { enviar(montarVenda(venda)) },
    // só o QR Code (SVG)
    qr: function (venda) {
      return baixar(venda).then(function (xml) { return qrSvg(tag(new DOMParser().parseFromString(xml, 'application/xml'), 'qrCode')) })
    },
  }
})()

// Sistema › Empresa (núcleo novo): os dados da empresa da instalação. O CNPJ é o destinatário que as notas de compra
// precisam ter; a UF e o ambiente servem para a SEFAZ; a senha do certificado A1 só é enviada quando informada (o
// arquivo nf.pfx fica em dados/certs/<CNPJ>/)
window.Iza = window.Iza || {}

Iza.empresa = (function () {
  var aberta = null
  var UFS = ['AC', 'AL', 'AM', 'AP', 'BA', 'CE', 'DF', 'ES', 'GO', 'MA', 'MG', 'MS', 'MT', 'PA', 'PB', 'PE', 'PI', 'PR', 'RJ', 'RN', 'RO', 'RR', 'RS', 'SC', 'SE', 'SP', 'TO']

  function abrir() {
    if (aberta && !aberta.destroyed) {
      aberta.show()
      return aberta.toFront()
    }
    var janela = Iza.desktop.janela({
      title: 'Empresa',
      iconCls: 'iza-ico-janela',
      width: 560,
      height: 400,
      layout: 'fit',
      items: [{
        xtype: 'form', itemId: 'form', bodyPadding: 14, scrollable: 'y', layout: 'anchor', defaults: { anchor: '100%', labelWidth: 130 },
        items: [
          { xtype: 'textfield', itemId: 'cnpj', fieldLabel: 'CNPJ *', maxLength: 18, emptyText: 'só os números ou com a máscara' },
          { xtype: 'textfield', itemId: 'razao', fieldLabel: 'Razão social *', maxLength: 100 },
          { xtype: 'textfield', itemId: 'fantasia', fieldLabel: 'Nome fantasia', maxLength: 100 },
          { xtype: 'textfield', itemId: 'ie', fieldLabel: 'Inscrição estadual', maxLength: 20, anchor: '60%' },
          { xtype: 'combo', itemId: 'uf', fieldLabel: 'UF *', store: UFS, editable: false, forceSelection: true, anchor: '45%' },
          {
            xtype: 'radiogroup', itemId: 'ambiente', fieldLabel: 'Ambiente', columns: 2,
            items: [{ boxLabel: 'Produção', name: 'amb', inputValue: 'P', checked: true }, { boxLabel: 'Homologação', name: 'amb', inputValue: 'H' }],
          },
          { xtype: 'textfield', itemId: 'certSenha', fieldLabel: 'Senha do certificado', inputType: 'password', emptyText: 'em branco: mantém a atual' },
          { xtype: 'component', cls: 'iza-dica', margin: '0 0 0 135', html: 'O arquivo do certificado A1 vai em dados\\certs\\&lt;CNPJ&gt;\\nf.pfx (ao lado do sistema).' },
        ],
      }],
      buttons: [
        { text: 'Gravar', iconCls: 'iza-ico-gravar', handler: function () { gravar() } },
        { text: 'Fechar', iconCls: 'iza-ico-cancelar', handler: function () { janela.close() } },
      ],
    })
    var campo = function (id) { return janela.down('#' + id) }

    function gravar() {
      var requisicao = {
        cnpj: campo('cnpj').getValue(), razao: campo('razao').getValue(), fantasia: campo('fantasia').getValue(),
        ie: campo('ie').getValue(), uf: campo('uf').getValue(), ambiente: campo('ambiente').getValue().amb,
        certSenha: campo('certSenha').getValue() || null,
      }
      janela.setLoading('Gravando...')
      Iza.api.put('/empresa', requisicao).then(function (resposta) {
        janela.setLoading(false)
        if (!resposta.success)
          return Iza.api.falha(resposta, 'Erro ao gravar a empresa.')
        campo('certSenha').setValue('')
        var e = resposta.body
        Iza.desktop.atualizarEmpresa({ id: e.id, nome: e.fantasia || e.razao, cnpj: e.cnpj })
        Ext.toast('Empresa gravada', null, 'br')
      })
    }

    janela.setLoading('Carregando...')
    Iza.api.get('/empresa').then(function (resposta) {
      if (janela.destroyed) return
      janela.setLoading(false)
      var e = resposta.success && resposta.body
      if (!e)
        return campo('cnpj').focus(false, 100)
      campo('cnpj').setValue(Iza.fmt.cpfCnpj(e.cnpj))
      campo('razao').setValue(e.razao)
      campo('fantasia').setValue(e.fantasia)
      campo('ie').setValue(e.ie)
      campo('uf').setValue(e.uf)
      campo('ambiente').setValue({ amb: e.ambiente || 'P' })
    })
    aberta = janela
    return janela
  }

  Iza.desktop.registrar('empresa', abrir)
  return { abrir: abrir }
})()

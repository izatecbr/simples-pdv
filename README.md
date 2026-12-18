<p align="center"><img src="app/simples-pdv.png" width="96" alt="Simples PDV"></p>

# Simples PDV

**PDV e controle de estoque gratuito e de código aberto**, com cara de área de trabalho clássica: tela de
boas-vindas, ícones no papel de parede, menu Iniciar, barra de tarefas e cada módulo numa janela.

Projeto open source desenvolvido pela **[IzaTec](#contato)**, a empresa por trás do [IzaPay](https://www.izapay.com.br).
Software livre sob a **GNU GPL v3**: use, estude, modifique e distribua.

- Roda em **um computador da loja**, sem servidor e sem internet (só o Java instalado).
- Os outros computadores, tablets e celulares da loja usam **pelo navegador**.
- Os dados ficam **na sua máquina**, num arquivo só.

<p align="center"><img src="docs/1.png" alt="A área de trabalho do Simples PDV: ícones, menu Iniciar e barra de tarefas"></p>

---

## Sumário

- [Telas](#telas)

- [O que o Simples PDV faz](#o-que-o-simples-pdv-faz)
- [Instalação](#instalação)
- [Primeiro acesso](#primeiro-acesso)
- [Uso no dia a dia](#uso-no-dia-a-dia)
- [Problemas comuns](#problemas-comuns)
- [Para desenvolvedores](#para-desenvolvedores)
- [Licença](#licença)
- [Contato](#contato)

---

## Telas

<table>
  <tr>
    <td width="50%"><a href="docs/2.png"><img src="docs/2.png" alt="Lista de clientes"></a></td>
    <td width="50%"><a href="docs/3.png"><img src="docs/3.png" alt="Cadastro do cliente"></a></td>
  </tr>
  <tr>
    <td align="center"><b>Clientes</b>: busca por nome, CPF/CNPJ ou celular</td>
    <td align="center"><b>Cadastro do cliente</b>: celular, aniversário e endereço pelo CEP</td>
  </tr>
  <tr>
    <td width="50%"><a href="docs/4.png"><img src="docs/4.png" alt="Lista de produtos"></a></td>
    <td width="50%"><a href="docs/5.png"><img src="docs/5.png" alt="Cadastro do produto"></a></td>
  </tr>
  <tr>
    <td align="center"><b>Produtos</b>: unidade e fardo/caixa de compra, estoque e grupos</td>
    <td align="center"><b>Cadastro do produto</b>: preço digitado como no caixa, grupo e subgrupo</td>
  </tr>
  <tr>
    <td width="50%"><a href="docs/6.png"><img src="docs/6.png" alt="PDV"></a></td>
    <td width="50%"><a href="docs/7.png"><img src="docs/7.png" alt="Movimentações"></a></td>
  </tr>
  <tr>
    <td align="center"><b>PDV</b>: tudo no teclado, do código de barras ao pagamento</td>
    <td align="center"><b>Movimentações</b>: as vendas do dia e o caixa por meio de pagamento</td>
  </tr>
</table>

<p align="center"><sub>Telas com os <a href="#dados-de-demonstração">dados de demonstração</a> (fictícios). Clique para ampliar.</sub></p>

---

## O que o Simples PDV faz

| Área | Programas |
|---|---|
| **Vendas** | PDV: venda no teclado (bipa ou digita o código, `5x SKU` para quantidade), pagamento em Dinheiro (com troco), Pix, Débito e Crédito, e a consulta das vendas |
| **Cadastros** | Clientes, Fornecedores, Produtos (preço, promoção, estoque mínimo e máximo) e Grupos de Produtos |
| **Entradas** | Avulsas (entrada de estoque sem nota) e Transferências (compra para venda: 1 fardo vira 12 unidades) |
| **Financeiro** | Movimentações: as vendas e entradas do dia e o caixa por meio de pagamento |
| **Sistema** | Configurações: os dados da **empresa**, os **usuários** (administrador ou operador do caixa) e a **aparência** (tema) |

Mais:

- **Dois perfis**: o **administrador** faz tudo; o **operador** do caixa vê só o PDV, aberto direto e fixo.
- Cada um troca a **própria senha** pelo menu Iniciar › Trocar minha senha.
- **Temas** Azul e Cinza, escolhidos no menu Iniciar ou em Configurações › Aparência.
- Os campos de valor são digitados **como no caixa** (os números entram pela direita: `150` vira `1,50`).

> **NFC-e:** o Simples PDV emite a NFC-e da venda (tecla **F8** no PDV) e imprime o cupom pelo **serviço de emissão
> da IzaTec**. Para ativar na sua loja, fale com a equipe: [equipe@iza.tec.br](mailto:equipe@iza.tec.br).
>
> **Ainda não tem nesta versão:** Pix com QR Code automático, avisos por WhatsApp e importação da nota de compra (XML).
> Estas funções fazem parte do [IzaPay](https://www.izapay.com.br): [fale com a gente](#contato).

---

## Instalação

Você só precisa instalar **uma coisa**: o **Java 21** (ou mais novo), e só no computador que vai "rodar" o sistema.

### 1. Instale o Java 21

**Windows**

1. Acesse [adoptium.net](https://adoptium.net/temurin/releases/?version=21) e baixe o **Temurin 21 (JRE ou JDK)**
   para Windows, no formato **.msi**.
2. Abra o instalador e avance até o fim (as opções padrão servem).

**Linux** (Ubuntu, Debian, Mint)

```bash
sudo apt install openjdk-21-jre
```

**macOS**

Baixe o **Temurin 21** em [adoptium.net](https://adoptium.net/temurin/releases/?version=21) (formato `.pkg`) e instale.

Para conferir, abra o terminal (no Windows, o "Prompt de Comando") e digite `java -version`: deve aparecer `21` ou mais.

### 2. Baixe o Simples PDV

1. Na página do projeto, abra **Releases** e baixe o arquivo `simples-pdv.zip` da versão mais recente.
2. Descompacte numa pasta fixa, por exemplo `C:\SimplesPDV` (Windows) ou `~/SimplesPDV` (Linux e macOS).
   Evite a pasta Downloads: é ali que os dados vão ficar.

### 3. Inicie

**Windows:** abra a pasta `app` e dê **dois cliques em `servidor.bat`**. Ele sobe o sistema e, quando estiver pronto,
abre a janela do Simples PDV (imprimindo o cupom direto na impressora padrão) e cria o atalho **Simples PDV** na área
de trabalho. Loja com outros computadores? Veja [Outros computadores](#outros-computadores-tablets-e-celulares).

**Linux e macOS:** abra o terminal na pasta `app` e rode:

```bash
chmod +x iniciar.sh   # só na primeira vez
./iniciar.sh
```

Uma janela de terminal abre (deixe-a aberta: é o sistema rodando). No Linux e no macOS, o navegador abre sozinho em
**http://localhost:9191**.

> **Windows:** na primeira vez, o Firewall do Windows pergunta se libera o Java. Marque **Redes privadas** e clique em
> **Permitir acesso**. Sem isso, só este computador consegue usar o sistema.

### 4. Atalho na área de trabalho

No Windows, o `servidor.bat` cria o atalho **Simples PDV** na primeira vez: dois cliques nele sobem o sistema e abrem a
janela (se o sistema já estiver aberto, só abre a janela).

---

## Primeiro acesso

Entre com:

| Usuário | Senha |
|---|---|
| `admin` | `open` |

O sistema já vem com a loja **Simples PDV** cadastrada. Sugestão de primeiros passos:

1. **Iniciar › Trocar minha senha**: troque a senha `open` por uma só sua.
2. **Iniciar › Configurações › Empresa**: os dados da sua loja (razão social, nome fantasia, CNPJ, endereço pelo CEP).
3. **Configurações › Usuários**: crie um usuário para cada pessoa. **Operador do caixa** usa só o PDV;
   **Administrador** faz tudo. Quem esquecer a senha: o administrador usa **Definir senha**.
4. **Cadastros › Grupos de Produtos**: crie os grupos (Bebidas, Mercearia…).
5. **Cadastros › Produtos**: cadastre os produtos com o código de barras no campo SKU e o preço. Para controlar o
   estoque, marque "Controla estoque" na aba Estoque.
6. **Entradas › Avulsas**: lance o estoque inicial.
7. **Vendas › PDV**: venda!

> **Segurança:** a senha `open` é pública (está nesta página): troque logo no primeiro acesso. Use o Simples PDV na
> rede da loja e não deixe a porta 9191 aberta para a internet.

---

## Uso no dia a dia

### Abrir e fechar

- **Abrir:** dois cliques no atalho **Simples PDV** (ou no `servidor.bat`).
- **Fechar:** feche a janela do terminal.

### Outros computadores, tablets e celulares

Com o sistema aberto no computador principal (o servidor), os outros aparelhos **da mesma rede** (o mesmo Wi-Fi ou
cabo) usam pelo navegador, sem instalar nada. No servidor, abra o `servidor.bat` no Bloco de Notas e troque
`set "LOCAL=S"` por `set "LOCAL=N"`: ele deixa de abrir a janela sozinho e passa a mostrar o endereço para os outros,
por exemplo:

```
Nos computadores da loja, use o atalho criado pelo cliente.bat com o endereço desta máquina:
   http://192.168.0.10:9191
```

No próprio servidor, rode também o `cliente.bat` (informe `localhost`) para ter o atalho.

#### Atalho na área de trabalho dos outros computadores (Windows)

Copie o **`cliente.bat`** (da pasta `app`) para qualquer pasta do outro computador e dê dois cliques. Ele:

1. pergunta o endereço do servidor (o que a janela do `servidor.bat` mostra, ex.: `192.168.0.10`; a porta 9191 entra
   sozinha);
2. confere se o Simples PDV responde nesse endereço (se não, avisa e pergunta se cria assim mesmo);
3. cria o atalho **Simples PDV** na área de trabalho, com o ícone do sistema, abrindo numa janela própria (Edge ou
   Chrome em modo aplicativo, sem barra de endereço) que imprime o cupom direto na impressora padrão. Sem Edge nem
   Chrome, cria um atalho para o navegador padrão.

Não precisa de Java nesses computadores. Mudou o endereço do servidor? Rode o `cliente.bat` de novo. Para não
perguntar, preencha a linha `set "SERVIDOR="` no começo do arquivo antes de copiar (ex.: `set "SERVIDOR=192.168.0.10"`).

> Dica: no servidor, deixe o IP fixo (no roteador ou nas configurações de rede do Windows); se ele mudar, os atalhos
> param de achar o sistema.

### Onde ficam os dados

Na primeira vez, o sistema cria a pasta `app/dados`:

| Arquivo | O que é |
|---|---|
| `simples.mv.db` | **o banco de dados** (cadastros, vendas, estoque) |
| `jwt.chave` | a chave de segurança desta instalação (não compartilhe) |

### Backup

**Feche o sistema** e copie a pasta `app/dados` inteira para um pendrive, um HD externo ou uma nuvem. Faça isso todo dia.

Para restaurar: com o sistema fechado, coloque a pasta `dados` copiada de volta dentro da `app`.

### Atualizar para uma versão nova

1. Feche o sistema e **faça o backup** da pasta `app/dados`.
2. Baixe o zip da versão nova e descompacte por cima da pasta atual (ou numa pasta nova e copie a `dados` para dentro
   da `app` nova).
3. Inicie normalmente. Se a versão nova mudar o banco, ele é atualizado sozinho na primeira vez.

### Trocar a porta

O sistema usa a porta **9191**. Para trocar, abra o `servidor.bat` (ou o `iniciar.sh`) num editor de texto e mude a
linha `PORTA_PADRAO=9191` no começo do arquivo.

---

## Problemas comuns

| O que aparece | O que fazer |
|---|---|
| "O Simples PDV precisa do Java 21" | Instale o Java 21 (passo 1 da instalação) e abra o `servidor.bat` de novo |
| "Não achei o simples-pdv.jar nesta pasta" | Você baixou o código-fonte em vez do zip do **Releases**. Baixe o zip, ou gere o jar (veja [Gerar o jar](#gerar-o-jar)) |
| O navegador não abriu | Abra você mesmo: **http://localhost:9191** |
| "Port 9191 was already in use" e "O Simples PDV parou" | O sistema já está aberto em outra janela, ou outro programa usa a porta. Feche a outra janela ou [troque a porta](#trocar-a-porta) |
| Outro computador não acessa | Confira se está na mesma rede, se usou o endereço que o terminal mostrou e se o Firewall do Windows liberou o Java (Painel de Controle › Firewall do Windows › Permitir um aplicativo) |
| "Sessão expirada" | Entre de novo (a sessão dura 10 horas) |

Não resolveu? [Fale com a gente](#contato).

---

## Para desenvolvedores

### Estrutura do repositório

| Pasta | O que é |
|---|---|
| `app/` | o que vai para a loja: `servidor.bat`, `iniciar.sh`, os ícones, a `web` e o `simples-pdv.jar` (gerado pelo build) |
| `app/web/` | a interface: Ext JS 6.2.0 GPL (toolkit classic, do cdnjs) e os arquivos daqui, estáticos e sem build |
| `api/` | a API: Spring Boot 4, Java 21, H2 ou PostgreSQL. As mesmas rotas e o mesmo JSON da API do IzaPay |

A API entrega também a web: a tela fica em `/` e os serviços em `/api`. Um processo só, numa porta só.

### Gerar o jar

Precisa do JDK 21 e do Maven. **O próprio Maven já coloca o jar na pasta `app`**: não precisa copiar nada.

```bash
cd api
mvn package
```

- O jar executável sai em **`app/simples-pdv.jar`**, ao lado do `servidor.bat`, do `iniciar.sh` e da `web`. Quem faz isso
  é o `spring-boot-maven-plugin` no `api/pom.xml` (`<outputDirectory>${project.basedir}/../app</outputDirectory>`).
- Em `api/target/` fica só o jar intermediário do build (sem as dependências): esse não serve para rodar.
- Feche o sistema antes do `mvn package`: no Windows, o jar em uso fica travado e o build falha ao substituí-lo.

**Versão para o Releases:** gere o jar e zipe a pasta `app` **sem a pasta `dados`**, com o nome `simples-pdv.zip`.

### Desenvolver a web

A API lê a pasta `app/web` direto do disco, sem cache: com o `servidor.bat` rodando, edite um arquivo e dê F5 no
navegador.

| Arquivo | O que faz |
|---|---|
| `index.html` | carrega o Ext JS no tema escolhido e os módulos |
| `app.css` | boas-vindas, área de trabalho, barra, menu Iniciar e ícones (SVG embutido) |
| `app/login.js` | tela de boas-vindas |
| `app/desktop.js` | área de trabalho, barra de tarefas, menu Iniciar e janelas |
| `app/sessao.js`, `app/api.js` | o token no navegador e as chamadas à API |
| `app/formatos.js`, `app/campos.js` | formatos, unidades de medida e os campos `izamoeda`, `izaquantidade` e `izadata` |
| `app/pdv.js` | PDV |
| `app/clientes.js`, `fornecedores.js`, `produtos.js`, `grupos.js` | cadastros |
| `app/configuracoes.js` | Configurações (empresa, usuários e aparência) e a troca da própria senha |
| `app/avulsas.js`, `transferencias.js`, `notas.js` | entradas |
| `app/movimentacoes.js` | Movimentações |

**Novo módulo:**

1. Crie `app/<modulo>.js` com uma função `abrir()` que monta a janela por `Iza.desktop.janela({...})` e se registra
   com `Iza.desktop.registrar('<modulo>', abrir)`.
2. Inclua o `<script>` no `index.html`.
3. Acrescente o programa em `PROGRAMAS` no `app/desktop.js` (grupo do menu Iniciar; `atalho: true` = ícone na área
   de trabalho).

### API e banco de dados

Por padrão, o banco é **um arquivo** (H2 em `app/dados/simples.mv.db`): nada para instalar, ideal para uma loja.
Mas a API usa **JPA/Hibernate e Flyway**, então dá para trocar por **qualquer SGBD** com driver JDBC (PostgreSQL,
MySQL, MariaDB, SQL Server, Oracle…), só pela configuração:

1. Aponte `DB_URL`, `DB_USER` e `DB_PASSWORD` para o banco (veja [Configuração](#configuração-variáveis-de-ambiente)).
2. **PostgreSQL** já vem pronto: driver no `pom.xml` e migrations em `db/migration/postgresql`.
3. **Outro SGBD:** acrescente o driver JDBC no `pom.xml` e crie a pasta de migrations com o nome do banco no Flyway
   (ex.: `db/migration/mysql`, `db/migration/sqlserver`), adaptando o `V1__simples.sql` e o `V2__carga.sql` ao
   dialeto dele. O Flyway escolhe a pasta sozinho pela URL (`spring.flyway.locations=classpath:/db/migration/{vendor}`)
   e o Hibernate descobre o dialeto também pela URL: o código Java não muda.

Tudo fica num schema só (`simples`), criado pelo Flyway na primeira subida, já com a carga inicial (`V2__carga.sql`):
a loja **Simples PDV** e o usuário **admin**.

| Tabela | O que guarda |
|---|---|
| `tab_empresa` | a loja (uma por instalação) |
| `tab_usuario` | quem entra: admin faz tudo; sem admin (operador do caixa), só o PDV |
| `tab_cliente`, `tab_fornecedor`, `tab_grupo`, `tab_produto` | cadastros |
| `tab_produto_conversao`, `tab_produto_fornecedor` | compra para venda (1 CX = 12 UN) e o código do produto no fornecedor |
| `tab_operacao` + `tab_operacao_item` | toda movimentação: `V` venda, `A` aquisição (gera o a pagar), `E` entrada sem financeiro |
| `tab_operacao_pagto` | os pagamentos da operação (uma venda pode ter vários meios) |
| `tab_produto_transfer` | o histórico das transferências de compra para venda |

A coluna `fiscal` do produto guarda a aba Fiscal (NCM, CSOSN, CFOP...); na operação, as colunas `fiscal_*` ligam a
venda à NFC-e emitida.

Swagger (a documentação das rotas): http://localhost:9191/swagger-ui.html

### Configuração (variáveis de ambiente)

| Variável | Padrão | Para quê |
|---|---|---|
| `PORT` | `9191` | a porta (nos scripts, a linha `PORTA_PADRAO`) |
| `DB_URL` | H2 em `./dados/simples` | o banco. PostgreSQL: `jdbc:postgresql://localhost:5432/simples-pdv` |
| `DB_USER` / `DB_PASSWORD` | `sa` / vazio | acesso ao banco (no PostgreSQL, o usuário e a senha dele) |
| `JWT_SECRET` | chave pública de teste | a chave do token. Os scripts (`servidor.bat`, `iniciar.sh`) geram uma só da instalação. Subindo o jar na mão, **troque sempre** (veja abaixo): sem ela vale a chave padrão do repositório, que é pública, e qualquer um consegue montar um token válido |
| `WEB_DIR` | `./web` | a pasta da web que a API entrega |

### Gerar a chave do JWT_SECRET

São 64 bytes aleatórios em base64 (uns 88 caracteres). Gere uma vez, guarde e use sempre a mesma: trocar a chave
desloga todo mundo.

PowerShell (Windows):

```powershell
$b = New-Object byte[] 64; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

Linux, macOS ou Git Bash:

```bash
openssl rand -base64 64 | tr -d '\n'
```

Com o Node:

```bash
node -e "console.log(require('crypto').randomBytes(64).toString('base64'))"
```

A chave é segredo: não vai para o Git, nem para print ou chat. Fica só na variável de ambiente do servidor.

### Publicar em servidor, nuvem ou container

O Simples PDV é **um jar e uma pasta** (`app/simples-pdv.jar` + `app/web`), então roda onde houver Java 21: numa
**VPS** (qualquer provedor), na **Azure**, na **AWS**, no **GCP** ou em **container** (Docker, Kubernetes).
O que vale em qualquer um deles:

- **Variáveis de ambiente:** `JWT_SECRET` com uma chave só sua (obrigatório fora da máquina local) e, de preferência,
  um banco gerenciado no lugar do arquivo (`DB_URL`, `DB_USER`, `DB_PASSWORD`).
- **Dados persistentes:** se ficar no H2, a pasta `dados` precisa sobreviver a reinícios (um disco ou volume montado
  em `/app/dados`), com backup.
- **HTTPS:** coloque um proxy reverso (Nginx, Caddy, o Application Gateway da Azure, o Load Balancer da AWS ou do
  GCP) na frente, com certificado, encaminhando para a porta 9191.
- **Troque a senha `open`** do admin (Iniciar › Trocar minha senha) antes de expor o sistema na internet.

**Container (Docker)**, a partir da pasta `app` já com o jar gerado:

```dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY simples-pdv.jar ./
COPY web ./web
EXPOSE 9191
CMD ["java", "-jar", "simples-pdv.jar"]
```

```bash
docker build -t simples-pdv app
docker run -d -p 9191:9191 -e JWT_SECRET="<a sua chave>" -v simples-dados:/app/dados simples-pdv
```

A mesma imagem serve para os serviços gerenciados de container: **Azure Container Apps** ou App Service,
**AWS ECS/Fargate** ou App Runner e **Google Cloud Run**, com o banco gerenciado de cada um (Azure Database for
PostgreSQL, Amazon RDS, Cloud SQL).

**VPS** (Ubuntu, por exemplo): instale o Java 21, copie a pasta `app` e rode o `iniciar.sh`. Para subir junto com o
servidor, crie um serviço do systemd com `WorkingDirectory` na pasta `app`, o `java -jar simples-pdv.jar` e as
variáveis de ambiente.

### Dados de demonstração

Duas cargas montam uma distribuidora de bebidas fictícia (o "Depósito Bom Gole") para conhecer o sistema, apresentar
ou tirar prints. Você escolhe o que carregar:

| Arquivo | O que traz | Quando usar |
|---|---|---|
| [`docs/demo/carga_produtos.sql`](docs/demo/carga_produtos.sql) | a loja, os usuários `joana` (operadora do caixa), `carlos` (administrador) e os atendentes `marina`, `pedro` e `lucas` (com meta de vendas), todos com a senha `open`, clientes e fornecedores fictícios, refrigerantes, águas, cervejas e conveniência com os produtos de compra (fardo, pacote e caixa) e as conversões, o estoque, os mínimos e as metas | **sempre, primeiro** |
| [`docs/demo/carga_vendas.sql`](docs/demo/carga_vendas.sql) | as compras de anteontem (uma paga, duas a prazo), as transferências de ontem e um dia de vendas **hoje** (Dinheiro, Pix, Débito, Crédito e a prazo) | **depois** da de produtos, se quiser o sistema já com movimento |
| [`docs/demo/carga_vendas_2026.sql`](docs/demo/carga_vendas_2026.sql) | 1.158 vendas de janeiro a 15 de dezembro de 2026 (datas fixas), com sazonalidade de distribuidora: verão e Carnaval em alta, fim de semana forte, gelo e carvão no calor | **depois** da de produtos (com ou sem a de vendas), para a **Performance**: melhor mês, ranking (curva ABC) e matriz |

Só a de produtos: o sistema fica com o cadastro pronto e sem nenhuma operação, bom para demonstrar lançando ao vivo.

> **Atenção:** as cargas trocam os dados da loja pelos da demonstração. Para não misturar com os seus dados, use uma
> **cópia da pasta `app`** (ou rode antes de começar a usar de verdade). Rode cada uma **uma vez só**, num banco
> recém-criado: primeiro a de produtos e, se quiser, a de vendas.

#### Passo a passo no DBeaver (banco H2, o padrão)

**1. Crie o banco e feche o sistema**

Inicie o Simples PDV uma vez (`servidor.bat`), espere abrir o login e **feche a janela do terminal**. Isso cria o
arquivo `app/dados/simples.mv.db`. Com o sistema aberto, o arquivo fica travado e o DBeaver não conecta.

**2. Descubra o caminho do banco**

É a pasta `app/dados` + `simples` (**sem** o `.mv.db`), escrito com barras normais `/`. Exemplo, se o projeto está
em `C:\SimplesPDV`:

```
C:/SimplesPDV/app/dados/simples
```

**3. Crie a conexão**

1. No DBeaver: menu **Banco de dados › Nova conexão** (ou o ícone de tomada com `+`).
2. Escolha **H2 Embedded V.2** e clique em **Próximo**.
3. Selecione **Conectar por URL** e cole a URL abaixo, trocando o caminho pelo seu:

   ```
   jdbc:h2:file:C:/SimplesPDV/app/dados/simples;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;IFEXISTS=TRUE
   ```

4. **Usuário:** `sa` | **Senha:** deixe em branco.
5. Clique em **Testar conexão**. Na primeira vez, o DBeaver pede para baixar o driver do H2: aceite (**Download**).
6. Deu "Conectado"? Clique em **Concluir**.

> O `IFEXISTS=TRUE` é uma proteção: com o caminho errado, o H2 criaria um banco novo e vazio sem avisar; com ele,
> a conexão falha com "Database ... not found". Se aparecer esse erro, confira o caminho (passo 2).

**4. Rode os scripts**

1. Com a conexão selecionada: **Arquivo › Abrir arquivo…** e escolha o `docs/demo/carga_produtos.sql`.
2. No topo do editor, confira se a conexão ativa é a do Simples PDV.
3. Execute **como script**: **Alt+X** (ou o botão "Executar script"). Não use Ctrl+Enter, que roda só uma linha.
4. Quer o movimento também? Abra o `docs/demo/carga_vendas.sql` e execute do mesmo jeito (Alt+X).
5. Ao terminar sem erro, **desconecte** (botão direito na conexão › **Desconectar**). Se ficar conectado, o
   Simples PDV não abre, porque o arquivo continua travado.

**5. Abra o Simples PDV**

Inicie pelo `servidor.bat` e entre com `admin` / `open`. Comece por **Movimentações** (o dia de vendas), **Produtos**
e **Entradas › Transferências**.

**Se der errado**

| O que aparece | O que fazer |
|---|---|
| "Database may be already in use" | O Simples PDV (ou outra conexão do DBeaver) está aberto: feche e tente de novo |
| "Database ... not found" | O caminho está errado: confira o passo 2 (sem `.mv.db`, com barras `/`) |
| `Schema "SIMPLES" not found` | Script antigo (anterior a esta versão) e conexão sem os parâmetros da URL. Baixe as cargas atuais, que funcionam com ou sem eles |
| "Unsupported database file version" | O driver do DBeaver é antigo: em **Editar conexão › Configurações do driver › Bibliotecas**, troque pela versão **2.4.240** do H2 |
| "Unique index or primary key violation" | O script já foi rodado neste banco (ou a de vendas antes da de produtos). Para recomeçar: feche tudo, apague a pasta `app/dados` e volte ao passo 1 |

As datas da carga de vendas são relativas ao dia em que ela roda: as vendas sempre aparecem como "de hoje" nas
Movimentações.

### Contribuir

Encontrou um problema ou tem uma ideia? Abra uma **issue** no repositório. Pull requests são bem-vindos: mantenha o
padrão do código (nomes e comentários em português, sem build na web) e descreva o que mudou e como testou.

---

## Licença

Copyright (C) 2026 IzaTec. Software livre sob a **GNU General Public License v3.0 ou posterior**
(veja [LICENSE](LICENSE)).

- Vale para todo o repositório: a web (`app/web`) e a API (`api`).
- Quem distribuir uma versão modificada precisa manter a mesma licença e disponibilizar o código-fonte.
- O **Ext JS 6.2.0** é da Sencha, Inc., usado na **edição GPL** (carregado do cdnjs, não vem neste repositório).

---

## Contato

O Simples PDV é um projeto open source desenvolvido pela **IzaTec**.

Quer ativar a **emissão de NFC-e** na sua loja? Escreva para [equipe@iza.tec.br](mailto:equipe@iza.tec.br).

Precisa de **Pix automático, avisos por WhatsApp, várias lojas** ou suporte? Conheça o **IzaPay**, a versão completa.

| | |
|---|---|
| Site | [www.izapay.com.br](https://www.izapay.com.br) |
| E-mail | [equipe@iza.tec.br](mailto:equipe@iza.tec.br) |
| WhatsApp | [(11) 95894-0362](https://wa.me/5511958940362) |

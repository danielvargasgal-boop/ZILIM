# AgroEstoque — projeto Android

Aplicativo Android offline para controle de estoque. Os dados ficam em banco SQLite no próprio aparelho.

## Funções
- Cadastro de produto, texto/link de bula, quantidade inicial e unidade (L, mL, kg, g ou un).
- Saída em lote: adiciona vários produtos, confere saldo e confirma todos de uma vez.
- Baixa automática do estoque em transação: se um item não tiver saldo, a operação inteira não é gravada.
- Consulta de estoque atual e histórico de saídas.

## Como gerar o APK
1. Instale o Android Studio em um computador.
2. Extraia a pasta `AgroEstoqueAndroid`.
3. No Android Studio, escolha **Open** e selecione essa pasta.
4. Aguarde a sincronização do Gradle (é necessária internet nessa etapa para baixar as ferramentas).
5. Selecione **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. O APK de teste será criado em `app/build/outputs/apk/debug/app-debug.apk`.

## Observações
- O aplicativo funciona sem internet depois de instalado.
- Esta entrega é o projeto-fonte Android, não um APK já compilado.
- Faça cópias de segurança do aparelho; a desinstalação do app pode apagar o banco local.
- O campo “bula” guarda texto ou link informado pelo usuário; não baixa nem valida bulas automaticamente.
- Antes de usar em operação real, teste com dados fictícios e confira os saldos.

# Definicoes

plataforma = cinegate, uma plataforma de venda de ingressos para cinemas, que oferece diversas opções de integração e gerenciamento das vendas.
clientes = donos de cinemas, seja pequenos, medios ou grandes, que desejam vender ingressos para seus filmes de forma eficiente e segura.
usuarios = pessoas que compram ingressos para assistir aos filmes nos cinemas, podendo ser para filmes online ou presenciais.

# Sobre a plataforma

O cinegate e uma plataforma de venda de igressos para cinemas, seja online ou presencial, ele oferece um leque de 
opcoes para os clientes, no caso os donos de cinemas, que podem escolher como sera feito a integracao e o gerenciamento 
das vendas de ingressos atraves da plataforma.

# Sobre os clientes

Os clientes sao donos de cinemas, que podem ser pequenos, medios ou grandes, e que desejam vender ingressos para seus 
filmes de forma eficiente e segura. Eles podem escolher entre diversas opcoes de integracao e gerenciamento das vendas, 
de acordo com suas necessidades e preferencias.

# Sobre os usuarios

Os usuarios sao pessoas que compram ingressos para assistir aos filmes nos cinemas, podendo ser para filmes online ou 
presenciais. Eles podem acessar a plataforma do cinegate para escolher os filmes que desejam assistir, selecionar os 
horarios e assentos disponiveis, e realizar o pagamento de forma segura e pratica.

# Modelo de negocio

O modelo de negocio do cinegate e baseado na venda de ingressos para cinemas, seja online ou presencial. 

A plataforma cobra uma taxa sobre cada ingresso vendido, que sera definida de acordo com o volume de vendas e o tipo de cinema (pequeno, medio ou grande).

Tambem podera haver a possibilidade de oferecer planos de assinatura para os clientes, que permitam o acesso a 
funcionalidades adicionais da plataforma, como relatorios de vendas, analises de dados, etc.

Uma mensalidade fixa tambem podera ser cobrada dos clientes, para acesso a plataforma e suas funcionalidades, 
de acordo com o tipo de cinema e o volume de vendas.

# Como funciona o negocio (como devera funcionar)

Uma vez a plataforma implementada e online, apta a lidar com clientes e usuarios finais, em larga escala, o negocio devera funcionar da seguinte forma:

Um cliente interessado em vender ingressos para filmes que serao exibidos em seu cinema, acessa a plataforma do cinegate
e realiza o cadastro de seu cinema, informando os dados necessarios para a integracao e gerenciamento das vendas. Ainda nao
existe uma definicao clara de como isso sera feito, mas a ideia e que o cliente possa
- se cadastrar na plataforma.
- informar os dados do seu cinema, como nome, endereco, capacidade, etc.
- escolher as opcoes de integracao e gerenciamento das vendas, de acordo com suas necessidades.
- cadastrar os filmes que serao exibidos em seu cinema, informando os dados necessarios, como titulo, sinopse, duracao, etc.
- cadastrar os horarios e assentos disponiveis para cada filme, de acordo com a capacidade do cinema.
- nesse ponto o cliente devera oferecer uma configuracao de assentos, que permita ao usuario final escolher o assento desejado, de acordo com a disponibilidade.
- ter uma integracao adequada com a plataforma do cinegate, para que as vendas de ingressos sejam realizadas de forma eficiente e segura.
- nesse ponto o cliente precisara necessariamente de um mecanismo para validacao dos ingressos vendidos e apresentados pelos usuarios finais.

O usuario final, acessa a plataforma do cinegate atraves do site ou aplicativo CineGate, para entao efetuar a compra de
ingressos para os filmes que deseja assistir. Ele podera:
- acessar a plataforma do cinegate, atraves do site ou aplicativo.
- escolher o filme que deseja assistir, selecionando o horario e assento disponivel.
- realizar o pagamento de forma segura e pratica, utilizando os meios de pagamento disponiveis na plataforma.
- receber o ingresso digital, que podera ser apresentado no cinema para validacao e acesso ao filme.

A plataforma CineGate por sua vez, efetua a orquestracao de todo a jornada de compra do igresso, seguindo os seguintes passos:
- receber a requisicao de compra do ingresso, com os dados do usuario final e do filme escolhido.
- validar a disponibilidade do assento escolhido, verificando se o mesmo ainda esta disponivel para venda.
- processar o pagamento, utilizando os meios de pagamento disponiveis na plataforma.
- o pagamento devera ser informado ao cliente, ele devera receber diretamente, nenhum valor fica com a plataforma nesse momento, a plataforma apenas orquestra o processo de pagamento.
- gerar o ingresso digital, com os dados do usuario final e do filme escolhido, e enviar para o usuario final.
- o ingresso impresso devera conter um QR code, que sera utilizado para validacao do ingresso no cinema.
- o cliente devera ter um mecanismo para validar o ingresso apresentado pelo usuario final, utilizando o QR code impresso no ingresso.
- atualizar a disponibilidade do assento escolhido, marcando-o como vendido e indisponivel para futuras vendas.

# Casos de uso

Os casos de uso da plataforma CineGate podem ser divididos em dois cenarios principais:

1. Quando usuario ainda nao tem conta na plataforma, e deseja comprar um ingresso para um filme.

Cenario 1: 
    O usuario inicia o fluxo de cadastro na plataforma CineGate, informando seus dados pessoais e criando uma conta de usuario.
        Uma validacao de email e senha sera realizada, para garantir a autenticidade do usuario.
    O usuario criou a conta na plataforma CineGate, e deseja comprar um ingresso para um filme.
        O Filme esta na lista de filmes coletados pela plataforma de todos os cinemas cadastrados pelos clientes.
    Apos escolher o filme, o usuario devera selecionar o cinema onde deseja assistir o filme.
    Em seguida, o usuario devera escolher o horario e assento disponivel para o filme escolhido.
        Nesse ponto e necessario garantir a disponibilidade do assento escolhido, para que o usuario nao compre um assento ja vendido.
        Tambem precisa oferecer ao usuario a possibilidade de escolher o assento desejado, de acordo com a configuracao de assentos oferecida pelo cliente.
        Considerar PCD, criancas, idosos, etc.
    Logo apos, o usuario devera realizar o pagamento do ingresso, utilizando os meios de pagamento disponiveis na plataforma.
        Os meios de pagamento podem incluir cartao de credito, boleto bancario, pix, entre outros.
    Apos a confirmacao do pagamento, o sistema devera gerar o ingresso digital, conforme planejado, e enviar para o usuario final.
        O ingresso digital devera conter um QR code, que sera utilizado para validacao do ingresso no cinema.
    O usuario apresenta o ingresso digital no cinema, para validacao e acesso ao filme.
    O cliente devera ter um mecanismo para validar o ingresso apresentado pelo usuario final, utilizando o QR code impresso no ingresso.
    O usuario aproveita o filme.

Cenario 1: 
    O usuario inicia o fluxo de cadastro na plataforma CineGate, informando seus dados pessoais e criando uma conta de usuario.
        Uma validacao de email e senha sera realizada, para garantir a autenticidade do usuario.
    O usuario criou a conta na plataforma CineGate, e deseja comprar um ingresso para um filme.
        O usuario desiste da compra do ingresso, mas permanece com a conta criada na plataforma CineGate.

2. Quando usuario ja tem conta na plataforma, e deseja comprar um ingresso para um filme.

Cenario 1:
    O usuario inicia o fluxo de login na plataforma CineGate, informando seus dados de acesso. 
        Uma validacao de email e senha sera realizada, para garantir a autenticidade do usuario.
    O usuario logado na plataforma CineGate, deseja comprar um ingresso para um filme.
        O Filme esta na lista de filmes coletados pela plataforma de todos os cinemas cadastrados pelos clientes.
    Apos escolher o filme, o usuario devera selecionar o cinema onde deseja assistir o filme.
    Em seguida, o usuario devera escolher o horario e assento disponivel para o filme escolhido.
        Nesse ponto e necessario garantir a disponibilidade do assento escolhido, para que o usuario nao compre um assento ja vendido.
        Tambem precisa oferecer ao usuario a possibilidade de escolher o assento desejado, de acordo com a configuracao de assentos oferecida pelo cliente.
        Considerar PCD, criancas, idosos, etc.
    Logo apos, o usuario devera realizar o pagamento do ingresso, utilizando os meios de pagamento disponiveis na plataforma.
        Os meios de pagamento podem incluir cartao de credito, boleto bancario, pix, entre outros.
    Apos a confirmacao do pagamento, o sistema devera gerar o ingresso digital, conforme planejado, e enviar para o usuario final.
        O ingresso digital devera conter um QR code, que sera utilizado para validacao do ingresso no cinema.
    O usuario apresenta o ingresso digital no cinema, para validacao e acesso ao filme.
    O cliente devera ter um mecanismo para validar o ingresso apresentado pelo usuario final, utilizando o QR code impresso no ingresso.
    O usuario aproveita o filme.

Cenario 1:
    O usuario inicia o fluxo de login na plataforma CineGate, informando seus dados de acesso. 
        Uma validacao de email e senha sera realizada, para garantir a autenticidade do usuario.
    O usuario logado na plataforma CineGate, deseja comprar um ingresso para um filme.
        O usuario desiste da compra do ingresso, mas permanece com a conta criada e logado na plataforma CineGate.








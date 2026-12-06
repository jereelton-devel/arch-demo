# CINEGATE-PARTNER-SIMULATOR

> Simulação do sistema **externo** de um cinema parceiro (sessões, assentos, reservas, bilheteria).

## Objetivo
Permitir testar a integração com parceiros sem um cinema real. Representa um sistema de terceiros: porta fixa
(`:33010`), fora do Eureka e do ROUTER, com API própria (`/partner-simulator/api`) e header `X-Api-Key`.

## Funcionalidades
- Sessões: `GET /showtimes`, `GET /showtimes/{id}` (tipos de ingresso `INTEIRA`, `MEIA_ESTUDANTE`, `MEIA_IDOSO`,
  `PCD`; mapa de assentos `AVAILABLE`/`RESERVED`/`SOLD`, incluindo `WHEELCHAIR`/`COMPANION`).
- Reservas: `POST /reservations` (com `Idempotency-Key`), `.../{code}/confirm`, `.../{code}/release`.
- Ações de bilheteria (demonstração): `POST /showtimes/{id}/box-office-sales`, `POST /showtimes/{id}/cancel`,
  `POST /reservations/{code}/box-office-release`.
- Eventos para a plataforma: webhook pelo ROUTER, com a credencial do parceiro (`client_credentials` +
  `PTN-CINE-DEMO`) e assinatura HMAC (`RESERVATION_EXPIRED`, `RESERVATION_RELEASED`, `SHOWTIME_CANCELED`).
- Dados de demonstração criados na subida (`DemoDataLoader`) quando não há sessões.

## Dados e dependências
- Banco `cinegate_partner_simulator`: `showtimes`, `ticket_types`, `seats`, `reservations`.
- Chama: ROUTER (token + webhook de eventos). Chamado por: PARTNER-INTEGRATION (conector `SIMULATOR`).

## Jobs
`ReservationExpirationJob` (30 s): expira reservas vencidas e avisa a plataforma.

## Erros
Faixa `9000`–`9099`.

## Testes
64 testes.

## Pontos de atenção
- Não existe endpoint para criar sessões: a pasta 14 da Bruno cancela uma sessão e repetir a collection exige
  `down -v` (BACKLOG).
- Quando a cobrança passar ao parceiro (análise de negócio, L6), o simulador ganha um checkout/PIX simulado e os
  eventos de status da cobrança.
- Os códigos de tipo de ingresso em português são do "sistema do parceiro" e fazem parte do contrato (BACKLOG).

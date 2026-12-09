-include .env

MAKEFLAGS += --no-print-directory

DOCKER_COMPOSE_FILE ?= docker-compose.local.yml
COMPOSE := docker compose -f ${DOCKER_COMPOSE_FILE}
APP := $(COMPOSE) exec app
MVN := $(APP) ./mvnw

.DEFAULT_GOAL := help

help: ## Lista os comandos
	@grep -hE '^[a-zA-Z_-]+:.*?## ' Makefile | awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-28s\033[0m %s\n", $$1, $$2}'

define-environment:
	@echo "Using ${DOCKER_COMPOSE_FILE} file"

env: ## Cria o .env a partir do .env.example (não sobrescreve)
	@test -f .env || cp .env.example .env

build: ## Executa o build de todos os containers listados no docker-compose
	@make define-environment
	@$(COMPOSE) build --no-cache

build-cache: ## Build aproveitando o cache do Docker
	@$(COMPOSE) build

up: ## Sobe todos os containers (espera os healthchecks; a primeira subida baixa as dependências do Maven)
	@$(COMPOSE) up -d --wait

down: ## Encerra todos os containers
	@make define-environment
	@$(COMPOSE) down

restart: ## Restarta todos os containers
	@make down
	@make up

logs: ## Acompanha os logs da API
	@$(COMPOSE) logs -f --tail=200 app

logs-all: ## Acompanha os logs de todos os containers
	@$(COMPOSE) logs -f --tail=200

in: ## Lista os containers levantados para escolher um e entrar
	@bash scripts/in.sh

shell: ## Abre um shell no container da API
	@$(COMPOSE) exec -it app bash

psql: ## Abre o psql no banco da aplicação
	@$(COMPOSE) exec -it pgsql psql -U "${DB_USERNAME}" -d "${DB_DATABASE}"

compile: ## Recompila o código (o devtools reinicia a API com o código novo)
	@$(MVN) -q compile

TEST ?=
test: ## Roda os testes no banco _testing. Ex.: make test TEST="-Dtest=ProductApiTest"
	@$(COMPOSE) exec -e DB_DATABASE="${DB_DATABASE}_testing" app ./mvnw test $(TEST)

package: ## Gera o jar em target/
	@$(MVN) -q package -DskipTests

dependencies: ## Mostra a árvore de dependências do Maven
	@$(MVN) dependency:tree

migrate-fresh: ## Recria o banco do zero (apaga todos os dados); as migrations rodam na subida da API
	@test "${DOCKER_COMPOSE_FILE}" != "docker-compose.production.yml" || { echo "Recusado em produção."; exit 1; }
	@$(COMPOSE) exec pgsql psql -U "${DB_USERNAME}" -d postgres -c "DROP DATABASE IF EXISTS ${DB_DATABASE} WITH (FORCE);"
	@$(COMPOSE) exec pgsql psql -U "${DB_USERNAME}" -d postgres -c "CREATE DATABASE ${DB_DATABASE};"
	@$(COMPOSE) restart app

seed-products: ## Popula o banco local com 26 produtos de exemplo, com variantes e fotos (refaz o seed anterior)
	@test "${DOCKER_COMPOSE_FILE}" != "docker-compose.production.yml" || { echo "Recusado em produção."; exit 1; }
	@$(COMPOSE) exec -T pgsql psql -v ON_ERROR_STOP=1 -U "${DB_USERNAME}" -d "${DB_DATABASE}" < scripts/seed-products.sql

recreate-testing-database: ## Recria o banco usado pelos testes
	@$(COMPOSE) exec pgsql psql -U "${DB_USERNAME}" -d "${DB_DATABASE}" -c "DROP DATABASE IF EXISTS ${DB_DATABASE}_testing WITH (FORCE);"
	@$(COMPOSE) exec pgsql psql -U "${DB_USERNAME}" -d "${DB_DATABASE}" -c "CREATE DATABASE ${DB_DATABASE}_testing;"

check-admin-env: ## Confere SEED_ADMIN_* (a API cria a conta admin na subida)
	@test -n "$(SEED_ADMIN_NAME)" -a -n "$(SEED_ADMIN_EMAIL)" -a -n "$(SEED_ADMIN_PASSWORD)" || { echo "Defina SEED_ADMIN_NAME, SEED_ADMIN_EMAIL e SEED_ADMIN_PASSWORD no .env: a instalação cria a conta admin."; exit 1; }

install: ## Instala a aplicação para desenvolvimento (build, sobe, migrations e conta admin na subida)
	@make env
	@make check-admin-env
	@make build
	@make up
	@echo "Instalação concluída! API em http://localhost:${APP_PORT}"

.PHONY: help define-environment env build build-cache up down restart logs logs-all in shell psql compile test package \
	dependencies migrate-fresh seed-products recreate-testing-database check-admin-env install

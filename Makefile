# Needs Docker and make, nothing else.

.PHONY: up test pictures down forget

up: ## Build and start everything
	docker compose up --build --wait
	@echo "Open http://localhost:4100"

test: ## Run every test there is
	./test.sh

pictures: ## Take the pictures in the README again
	docker compose -f compose.test.yaml run --rm --build -v ./docs/pictures:/pictures browser-tests node pictures.mjs
	docker compose -f compose.test.yaml down --volumes

down: ## Stop it, and keep the answers
	docker compose down

forget: ## Stop it and throw the answers away
	docker compose down --volumes

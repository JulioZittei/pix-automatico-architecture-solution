.PHONY: up down logs demo test test-it test-python load-test clean

up:
	docker compose up --build -d

down:
	docker compose down -v

logs:
	docker compose logs -f

demo:
	./scripts/demo.sh

test:
	./mvnw verify
	dispatcher-lambda/.venv/bin/pytest dispatcher-lambda/tests --cov=dispatcher --cov-fail-under=90

test-it:
	./mvnw verify -Pit

load-test:
	k6 run k6/load-test.js

clean:
	./mvnw clean


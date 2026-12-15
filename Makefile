.PHONY: db-reset db-test-reset test-db test-be run-be check-fe run-fe mailpit todo-check run-be run-fe

db-reset:
	./database/reset_db.sh otel_db

db-test-reset:
	./database/reset_db.sh otel_db_test

test-db:
	mysql -uotel_app -potel_app123 --force -t --default-character-set=utf8mb4 otel_db < database/tests/10_schema_test.sql
	mysql -uotel_app -potel_app123 --force -t --default-character-set=utf8mb4 otel_db < database/tests/20_trigger_test.sql
	mysql -uotel_app -potel_app123 --force -t --default-character-set=utf8mb4 otel_db < database/tests/30_procedure_view_test.sql
	mysql -uotel_app -potel_app123 --force -t --default-character-set=utf8mb4 otel_db < database/tests/40_checkout_tx_test.sql

test-be:
	cd backend && ./mvnw -q verify

run-be:
	cd backend && ./mvnw spring-boot:run

check-fe:
	cd frontend && npm run check

run-fe:
	cd frontend && npm run dev

mailpit:
	mailpit

todo-check:
	@if grep -rnE "TODO|FIXME|XXX" --exclude-dir=node_modules --exclude-dir=target --exclude-dir=.git --exclude-dir=odev1 --exclude=Makefile --exclude=README.md --exclude=SPEC.md --exclude=SKILLS.md --exclude=ROADMAP_14_DAYS.md . ; then echo "HATA: TODO/FIXME/XXX bulundu"; exit 1; else echo "Temiz: TODO/FIXME/XXX yok."; fi
run-be:
	cd backend && \
	DB_USERNAME="$${DB_USERNAME:-otel_app}" \
	DB_PASSWORD="$${DB_PASSWORD:-otel_app123}" \
	JWT_SECRET="$${JWT_SECRET:-$$(openssl rand -base64 32)}" \
	./mvnw spring-boot:run

run-fe:
	cd frontend && npm run dev

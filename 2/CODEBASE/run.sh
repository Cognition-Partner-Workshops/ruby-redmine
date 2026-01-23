#!/bin/bash

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

case "${1:-help}" in
    build)
        echo "Building application..."
        ./mvnw clean package -DskipTests
        ;;
    test)
        echo "Running tests..."
        ./mvnw test
        ;;
    run)
        echo "Starting application..."
        ./mvnw spring-boot:run
        ;;
    docker-build)
        echo "Building Docker image..."
        ./mvnw clean package -DskipTests
        docker build -t redmine-spring-boot:latest .
        ;;
    docker-run)
        echo "Starting with Docker Compose..."
        docker-compose up -d
        ;;
    docker-stop)
        echo "Stopping Docker Compose..."
        docker-compose down
        ;;
    lint)
        echo "Running code style check..."
        ./mvnw fmt:check
        ;;
    format)
        echo "Formatting code..."
        ./mvnw fmt:format
        ;;
    coverage)
        echo "Generating coverage report..."
        ./mvnw test jacoco:report
        echo "Report available at: target/site/jacoco/index.html"
        ;;
    help|*)
        echo "Usage: $0 {build|test|run|docker-build|docker-run|docker-stop|lint|format|coverage|help}"
        echo ""
        echo "Commands:"
        echo "  build        - Build the application (skip tests)"
        echo "  test         - Run all tests"
        echo "  run          - Start the application locally"
        echo "  docker-build - Build Docker image"
        echo "  docker-run   - Start with Docker Compose"
        echo "  docker-stop  - Stop Docker Compose"
        echo "  lint         - Check code style"
        echo "  format       - Format code"
        echo "  coverage     - Generate test coverage report"
        echo "  help         - Show this help message"
        ;;
esac

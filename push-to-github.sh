#!/bin/bash
set -e

PROJECT_DIR="/Users/noahweirdo/Library/Application Support/Claude/local-agent-mode-sessions/ccf11a93-5cba-4f7c-98ff-bf76120c38da/f7cf30a4-126a-4774-9f4b-5d329654525e/local_dba2eb93-afb2-4ef5-83f2-5e119a7cc9ff/outputs/webmethods-java-kotlin-project"

cd "$PROJECT_DIR"

echo "==> Removing stale git lock (if any)..."
rm -f .git/index.lock

echo "==> Configuring git identity..."
git config user.email "noahisaacshirey@gmail.com"
git config user.name "Noah I"

echo "==> Staging all files..."
git add -A

echo "==> Committing..."
git commit -m "Initial commit: Java/Kotlin Spring Boot order processing microservices with unit tests" || echo "(Nothing new to commit — already committed)"

echo "==> Checking gh auth..."
gh auth status

echo "==> Creating repo and pushing..."
if gh repo create webmethods-java-kotlin-project --public --source=. --push; then
    echo ""
    echo "SUCCESS! Repo is live at:"
    echo "https://github.com/$(gh api user --jq .login)/webmethods-java-kotlin-project"
else
    echo "Repo may already exist — trying alternate push..."
    GH_USER=$(gh api user --jq .login)
    git remote remove origin 2>/dev/null || true
    git remote add origin "https://github.com/$GH_USER/webmethods-java-kotlin-project.git"
    git push -u origin master || git push -u origin main
    echo ""
    echo "SUCCESS! Repo is live at:"
    echo "https://github.com/$GH_USER/webmethods-java-kotlin-project"
fi

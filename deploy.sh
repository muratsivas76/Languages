#!/bin/bash

# ==============================================================================
# Project: Languages Deployment Script
# Description: Automated pipeline to initialize Git, stage assets, commit,
#              and force-push the source repository safely to GitHub.
# Author: Murat
# License: GPL v3
# ==============================================================================

# Exit immediately if any command responds with a non-zero exit status code
set -e

echo "===================================================="
echo "🚀 Starting Languages deployment pipeline..."
echo "===================================================="

# Step 1: Purge any existing historical repository tracking data to avoid collisions
if [ -d ".git" ]; then
    echo "⚠️  Removing historical git directory..."
    rm -rf .git
fi

# Step 2: Initialize a clean, fresh git repository
echo "📦 Initializing clean source tracking..."
git init

# Step 3: Stage all project directories and source files
echo "📂 Staging all local assets and configuration files..."
git add .

# Step 4: Record the current baseline snapshot as a commit
echo "💾 Committing source snapshot..."
git commit -m "Languages"

# Step 5: Map the origin pointer to the remote GitHub repository
echo "🔗 Mapping origin to the GitHub repository..."
git remote add origin https://github.com/muratsivas76/Languages.git

# Step 6: Rename the active branch to the modern standard name
echo "🌿 Renaming the branch to main..."
git branch -M main

# Step 7: Enforce a forced synchronization to the remote repository
echo "📤 Force-pushing the repository to GitHub..."
git push -u origin main --force

# Step 8: Purge the local git metadata so only the plain source tree remains
echo "🧹 Removing local git metadata..."
rm -rfv .git

echo "===================================================="
echo "✅ Deployment processing successfully executed!"
echo "===================================================="

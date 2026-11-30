# Run on Windows, from anywhere. Copies commits made in the sandbox into this
# repository as sandbox/<branch>. Nothing is merged and nothing is pushed.
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent

$id = docker ps --quiet --filter "label=weightcal.sandbox=true"
if (-not $id) { throw "The sandbox container is not running. Open it in VS Code first." }

$bundle = Join-Path $env:TEMP "weightcal-sandbox.bundle"
docker exec $id git -C /workspaces/WeightCalTracker bundle create /tmp/sandbox.bundle --branches
if ($LASTEXITCODE -ne 0) { throw "Could not pack the commits in the sandbox." }
docker cp "${id}:/tmp/sandbox.bundle" $bundle
if ($LASTEXITCODE -ne 0) { throw "Could not copy the commits out of the sandbox." }

git -C $repo fetch $bundle "+refs/heads/*:refs/remotes/sandbox/*"
if ($LASTEXITCODE -ne 0) { throw "git fetch failed." }
Remove-Item $bundle

# Files that can run code on this PC when the project is opened or built.
$sensitive = @(
    '.devcontainer', '.claude', '.vscode', '.idea', '.gitattributes',
    'gradle', 'gradlew', 'gradlew.bat', 'gradle.properties',
    '*.gradle', '*.gradle.kts', 'buildSrc'
)
foreach ($branch in git -C $repo for-each-ref --format="%(refname:short)" refs/remotes/sandbox) {
    "`n== $branch =="
    git -C $repo log --oneline "HEAD..$branch"
    $changed = git -C $repo diff --name-only "HEAD...$branch" -- $sensitive
    if ($changed) {
        Write-Warning "Review these before building or opening the project:"
        $changed
    }
}
"`nReview with:  git diff HEAD...sandbox/<branch>"
"Then merge:   git merge sandbox/<branch>"

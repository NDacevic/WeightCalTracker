# Run on Windows. Copies the commits made in the sandbox into this repository as
# sandbox/<branch> (sandbox/HEAD is the branch the sandbox has checked out).
# Nothing is merged and nothing is pushed.
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\common.ps1"

Assert-Sandbox

# The sandbox's Git remote only works while it runs: this starts it.
Invoke-Sbx exec $name true | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Could not start the sandbox." }

# Two steps: into the clean copy, then into this repository.
git -C $source fetch sandbox-weightcal
if ($LASTEXITCODE -ne 0) { throw "Could not fetch from the sandbox." }
git -C $repo fetch $source "+refs/remotes/sandbox-weightcal/*:refs/remotes/sandbox/*"
if ($LASTEXITCODE -ne 0) { throw "git fetch failed." }

# Files that can run code on this PC when the project is opened or built.
$sensitive = @(
    '.devcontainer', 'sandbox', '.claude', '.vscode', '.idea', '.gitattributes',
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
"`nReview with:  git diff HEAD...sandbox/HEAD"
"Then merge:   git merge sandbox/HEAD"

$ErrorActionPreference = "Stop"

$projectRoot = $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($projectRoot)) {
    throw "Place this script in the CricketLocal project root and run it from there."
}

$filePath = Join-Path $projectRoot "cricklocal-frontend\src\pages\PublicSeriesDisplay.tsx"
if (-not (Test-Path -LiteralPath $filePath)) {
    throw "PublicSeriesDisplay.tsx was not found at: $filePath"
}

$encoding = [System.Text.UTF8Encoding]::new($false)
$content = [System.IO.File]::ReadAllText($filePath, [System.Text.Encoding]::UTF8)

$sectionMarker = 'aria-labelledby="series-teams-heading"'
if ($content.Contains($sectionMarker)) {
    throw "The Teams & Captains section already exists. No changes were made."
}

$anchor = '        <section className="grid grid-cols-2 gap-4 lg:grid-cols-4">'
$firstIndex = $content.IndexOf($anchor, [System.StringComparison]::Ordinal)
$lastIndex = $content.LastIndexOf($anchor, [System.StringComparison]::Ordinal)
if ($firstIndex -lt 0 -or $firstIndex -ne $lastIndex) {
    throw "Could not find exactly one statistics-section insertion point. No changes were made."
}

$backupPath = "$filePath.backup_$(Get-Date -Format 'yyyyMMdd_HHmmss')"
Copy-Item -LiteralPath $filePath -Destination $backupPath

$section = @'
        <section aria-labelledby="series-teams-heading" className="space-y-3">
          <div>
            <h2 id="series-teams-heading" className="text-lg font-bold text-gray-800">
              Participating Teams & Captains
            </h2>
            <p className="text-sm text-gray-500">
              Teams registered in this series and their current captains.
            </p>
          </div>

          {series.teams && series.teams.length > 0 ? (
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {series.teams.map((team) => (
                <div
                  key={team.teamId}
                  className="rounded-xl border border-gray-200 bg-white p-4 shadow-sm"
                >
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <h3 className="text-base font-semibold text-gray-800">
                        {team.teamName}
                      </h3>
                      <p className="mt-1 text-xs font-medium uppercase tracking-wide text-gray-500">
                        {team.shortName}
                      </p>
                    </div>
                    {team.drawNumber != null && (
                      <span className="shrink-0 rounded-full bg-gray-100 px-2.5 py-1 text-xs font-semibold text-gray-600">
                        Draw {team.drawNumber}
                      </span>
                    )}
                  </div>
                  <div className="mt-3 border-t border-gray-100 pt-3">
                    <p className="text-xs text-gray-500">Team Captain</p>
                    <p className="mt-1 text-sm font-semibold text-gray-800">
                      {team.captainName || "Captain not assigned"}
                    </p>
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <div className="rounded-xl border border-gray-200 bg-white p-5 text-sm text-gray-500">
              No teams have been added to this series yet.
            </div>
          )}
        </section>

'@

$updatedContent = $content.Insert($firstIndex, $section)
[System.IO.File]::WriteAllText($filePath, $updatedContent, $encoding)

Write-Host "Added the Participating Teams & Captains section below the series header."
Write-Host "Backup created: $backupPath"
Write-Host "Only this frontend file was changed."

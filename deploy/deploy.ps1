# 흔적 배포 (PC → 오라클 VM). 프로젝트 루트에서: powershell -File deploy\deploy.ps1
#   1) 백엔드 jar 빌드  2) 프론트 빌드(API 주소 = https://SITE_HOST)  3) 서버로 복사  4) docker compose 로 재시작
# 서버 첫 준비(스왑 · Docker · 방화벽 · 비밀 값)는 server-setup.sh 가 한다.
param(
    [string]$ServerIp = '129.225.243.119',
    # 주소창에 쓸 도메인 (DuckDNS 무료 도메인 → 서버 IP). 비우면 IP 로 만든 sslip.io 주소
    [string]$SiteHost = 'heunjeok.duckdns.org',
    [string]$KeyPath = "$env:USERPROFILE\Downloads\ssh-key-2026-12-02.key",
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$siteHost = if ($SiteHost) { $SiteHost } else { ($ServerIp -replace '\.', '-') + '.sslip.io' }
$target = "ubuntu@$ServerIp"
$sshOpts = @('-i', $KeyPath, '-o', 'BatchMode=yes')

if (-not $SkipBuild) {
    Push-Location "$root\backend"
    mvn -q -o -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw '백엔드 빌드 실패' }
    Pop-Location

    Push-Location "$root\frontend"
    $env:VITE_API_BASE_URL = "https://$siteHost"
    npm run build
    $code = $LASTEXITCODE
    Remove-Item Env:VITE_API_BASE_URL
    if ($code -ne 0) { throw '프론트 빌드 실패' }
    Pop-Location
}

$jar = Get-ChildItem "$root\backend\target\bookcanvas-backend-*.jar" | Where-Object { $_.Name -notlike '*plain*' } | Select-Object -First 1
if (-not $jar) { throw 'jar 가 없습니다' }

# scp 는 'D:\...' 의 'D:' 를 서버 이름으로 읽을 수 있어서, 프로젝트 루트로 옮겨 상대 경로로 보낸다
Push-Location $root
try {
    function Invoke-Remote([string]$exe, [string[]]$arguments) {
        # PowerShell 5.1 은 프로그램이 stderr 에 쓴 진행 메시지를 오류로 보고 멈추므로, 성공 여부는 종료 코드로만 판단
        $ErrorActionPreference = 'Continue'
        & $exe @sshOpts @arguments 2>&1 | ForEach-Object { "$_" }
        if ($LASTEXITCODE -ne 0) { throw "$exe 실패: $($arguments -join ' ')" }
    }
    $jarRel = 'backend/target/' + $jar.Name

    # 서버 준비 (처음 한 번만 실제로 일하고, 그다음부터는 건너뜀)
    Invoke-Remote scp @('deploy/server-setup.sh', "${target}:/tmp/server-setup.sh")
    Invoke-Remote ssh @($target, "bash /tmp/server-setup.sh $siteHost")
    # 도메인을 바꿨을 때 서버 .env 의 SITE_HOST 한 줄만 고친다 (다른 비밀 값은 그대로)
    Invoke-Remote ssh @($target, "sed -i 's/^SITE_HOST=.*/SITE_HOST=$siteHost/' ~/heunjeok/.env")

    # 파일 올리기
    Invoke-Remote scp @('deploy/docker-compose.yml', 'deploy/Caddyfile', 'deploy/backend.Dockerfile', 'deploy/mysql.cnf', "${target}:heunjeok/")
    Invoke-Remote scp @($jarRel, "${target}:heunjeok/app.jar")
    Invoke-Remote ssh @($target, 'rm -rf ~/heunjeok/site-new')
    Invoke-Remote scp @('-r', 'frontend/dist', "${target}:heunjeok/site-new")
    Invoke-Remote ssh @($target, 'cd ~/heunjeok && rm -rf site && mv site-new site && chmod -R a+rX site')

    # 재시작
    Invoke-Remote ssh @($target, 'cd ~/heunjeok && sudo docker compose up -d --build && sudo docker image prune -f >/dev/null')
    # site 폴더를 통째로 바꿔 끼웠으므로, 켜져 있던 Caddy 는 지워진 옛 폴더를 계속 보고 있어요(→ 404).
    # 다시 시작해서 새 site 폴더를 보게 해요.
    Invoke-Remote ssh @($target, 'cd ~/heunjeok && sudo docker compose restart caddy')
} finally {
    Pop-Location
}
Write-Host "배포 완료: https://$siteHost"

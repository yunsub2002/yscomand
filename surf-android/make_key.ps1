# 플레이스토어 올리기용 서명 열쇠 만들기. 결과는 문서 폴더에 저장하고, GitHub 에 넣을 글자를 클립보드에 복사한다.
$ErrorActionPreference = 'Stop'
$dir = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'BigWaveSurf_key'
$pfx = Join-Path $dir 'bigwave-upload.pfx'
New-Item -ItemType Directory -Force $dir | Out-Null
if (Test-Path $pfx) {
  Write-Host "이미 만든 열쇠가 있어요: $pfx"
  Write-Host '새로 만들지 않고, 이 열쇠의 글자를 다시 복사합니다.'
} else {
  $a = Read-Host '열쇠 비밀번호를 정해 주세요 (영어와 숫자, 8자 이상)' -AsSecureString
  $b = Read-Host '한 번 더 입력해 주세요' -AsSecureString
  $pa = (New-Object System.Net.NetworkCredential('', $a)).Password
  $pb = (New-Object System.Net.NetworkCredential('', $b)).Password
  if ($pa -cne $pb) { Write-Host '두 비밀번호가 달라요. 다시 실행해 주세요.'; exit 1 }
  if ($pa -notmatch '^[A-Za-z0-9]{8,}$') { Write-Host '영어와 숫자만 써서 8자 이상으로 정해 주세요.'; exit 1 }
  $c = New-SelfSignedCertificate -Type Custom -Subject 'CN=BigWaveSurf Upload' -KeyAlgorithm RSA -KeyLength 2048 -HashAlgorithm SHA256 `
    -KeyExportPolicy Exportable -KeyUsage DigitalSignature -NotAfter (Get-Date).AddYears(30) -CertStoreLocation 'Cert:\CurrentUser\My'
  Export-PfxCertificate -Cert $c -FilePath $pfx -Password $a | Out-Null
  Remove-Item "Cert:\CurrentUser\My\$($c.Thumbprint)" -DeleteKey
  Write-Host "열쇠를 만들었어요: $pfx"
}
Set-Clipboard ([Convert]::ToBase64String([IO.File]::ReadAllBytes($pfx)))
Write-Host ''
Write-Host 'ANDROID_KEY_B64 에 넣을 글자를 복사했어요. GitHub Secrets 에 바로 붙여 넣으세요.'
Write-Host 'ANDROID_KEY_PASSWORD 에는 방금 정한 비밀번호를 직접 입력하세요.'
Write-Host '열쇠 파일과 비밀번호는 다른 곳(USB 등)에도 보관하고, 채팅이나 GitHub 폴더에는 넣지 마세요.'

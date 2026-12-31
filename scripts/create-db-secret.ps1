# Crée dans le cluster les mots de passe PostgreSQL, tirés au hasard. Rien n'est écrit dans le dépôt.
$ErrorActionPreference = 'Stop'

function New-Password {
    $bytes = New-Object byte[] 24
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    $rng.Dispose()
    -join ($bytes | ForEach-Object { $_.ToString('x2') })
}

kubectl create namespace shop --dry-run=client -o yaml | kubectl apply -f - | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Cluster injoignable : lancer minikube start' }

# Les mots de passe sont enregistres dans le volume de PostgreSQL : ne jamais les remplacer
$existing = kubectl -n shop get secret postgres-passwords --ignore-not-found -o name
if ($existing) {
    Write-Output 'Le secret postgres-passwords existe deja, rien a faire.'
    exit 0
}

$secret = @{
    apiVersion = 'v1'
    kind       = 'Secret'
    metadata   = @{ name = 'postgres-passwords'; namespace = 'shop' }
    stringData = @{
        admin      = New-Password
        catalog    = New-Password
        orders     = New-Password
        deliveries = New-Password
    }
}
$secret | ConvertTo-Json | kubectl create -f -
exit $LASTEXITCODE

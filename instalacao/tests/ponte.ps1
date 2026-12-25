# roda o bloco no PowerShell com os comandos do Windows imitados. A rede de casa e 127.77.0.x (enderecos locais de verdade).
param($cenario)
$bloco = Get-Content -Raw ./ponte-pc.txt
$bloco = $bloco -replace '\$eu = New-Object[^\n]+', '$eu = [pscustomobject]@{}; $eu | Add-Member ScriptMethod IsInRole { $global:adm }' -replace '\[Security\.Principal\.WindowsBuiltInRole\]::Administrator','1'
$global:adm = $cenario -ne 'semadm'; $global:log = @()
function global:Get-NetIPAddress { param($AddressFamily) if ($cenario -ne 'semts') { [pscustomobject]@{IPAddress='100.99.0.7'} }; [pscustomobject]@{IPAddress='100.20.1.1'}; [pscustomobject]@{IPAddress='127.77.0.10'} }
function global:Get-NetIPConfiguration { [pscustomobject]@{IPv4DefaultGateway=[pscustomobject]@{NextHop='127.77.0.1'};IPv4Address=[pscustomobject]@{IPAddress='127.77.0.10'}}; [pscustomobject]@{IPv4DefaultGateway=$null;IPv4Address=[pscustomobject]@{IPAddress='100.99.0.7'}} }
function global:Start-Service { $global:log += "start $args" }
function global:netsh { $global:log += "netsh $args"; if ("$args" -match 'add .*connectaddress=(\S+)' -and $cenario -ne 'naopega') { Start-Process python3 -ArgumentList '-c',"`"import socket;s=socket.socket();s.setsockopt(1,2,1);s.bind(('100.99.0.7',5555));s.listen(5);s.settimeout(9);s.accept()`"" ; Start-Sleep 1 } }
function global:Remove-NetFirewallRule { param($DisplayName,$ErrorAction) $global:log += "fwdel $DisplayName" }
function global:New-NetFirewallRule { param($DisplayName,$Direction,$Action,$Protocol,$LocalPort,$RemoteAddress) $global:log += "fwadd $DisplayName $Direction $Action $Protocol $LocalPort $RemoteAddress" }
Invoke-Expression $bloco
"LOG: " + ($global:log -join ' | ')

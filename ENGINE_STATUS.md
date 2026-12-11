# Engine integration status — QT-AS VPN 5.0

| Component | Source status | Runtime verification |
|---|---|---|
| sing-box libbox dependency | Declared (`1.14.0`) | Not resolved in this offline workspace |
| Libbox setup | Implemented in `QtApplication` | Not run |
| CommandServer lifecycle | Implemented in `QtVpnService` | Not run |
| Android VpnService / TUN | Implemented in `QtVpnService.openTun` | Not run |
| VLESS / VMess / Trojan config conversion | Implemented for common URI forms | Not tested against a running core |
| Happ crypt4 decryption | Not implemented; provider format required | Not applicable |
| APK build | Not available in this workspace | Not built |

Do not advertise this source snapshot as a tested production VPN until it has compiled against the selected libbox artifact and passed on-device connection, traffic, disconnect, network-switch and invalid-profile tests.

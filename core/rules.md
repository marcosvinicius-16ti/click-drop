# Click Drop — Regras Base (v0.3)

- **Escassez inicial:** começa com 15% de chance (`Baixa`) e +1 moeda base.
- **Sorte relativa:** cada tier aplica um bônus percentual sobre a chance atual, arredondando para cima.
- **Áreas e tiers permanentes:** upgrades são comprados uma única vez e agrupados por área. A Área 1 se chama **Sorte de principiante**.
- **Crítico armado (Dedo de ouro):** ao acertar com o tier desbloqueado, há 20% de chance de armar o próximo clique para dobrar o valor ganho.
- **Mão fantasma (130 moedas):** clica automaticamente a cada 2 segundos (disparado pela camada de plataforma via `tickAutoClick()`), podendo sofrer efeito do crítico.
- **Desbloqueio de área (Um passo a frente):** fecha o ciclo da Área 1 e libera a próxima área.
- **Núcleo desacoplado:** `core/model` e `core/engine` não dependem de UI, console, Android ou I/O de disco.

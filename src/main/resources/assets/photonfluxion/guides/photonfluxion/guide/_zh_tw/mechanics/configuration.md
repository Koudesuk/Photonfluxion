---
navigation:
  title: 設定與相容性
  icon: photonfluxion:wrench
  parent: mechanics.md
  position: 30
---

# 設定與相容性

## 設定

所有平衡數值都是每個世界各自儲存的**伺服器**設定(`serverconfig/photonfluxion-server.toml`)：收集器半徑與係數、
聚合器效率、FE 消耗與射程、反射損失、對撞室每光子 FE 與上限、活化器的最低光子束、每次轉換的光子數與錠數、最短轉換時間、
光子緩衝與 FE、光子束傷害與交叉光子束(火花半徑與間隔)、偵測器範圍、扳手的光源顯示範圍，以及光子方塊的光子預算倍率與紅石脈衝。

在單人世界中可從 *模組 → Photonfluxion → 設定* 修改。安裝 **Cloth Config** 後，畫面會列出每個選項的說明與允許範圍；
未安裝時則使用 NeoForge 內建的設定畫面。

## 其他模組

| 模組 | 功能 |
| --- | --- |
| JEI | 每個物品的說明頁；列出配方的「光子活化器」頁面；光子活化器也會列在「光照活化」頁面上 |
| Jade | 按住Shift看向機器時顯示詳細診斷資訊 |
| Cloth Config | 設定畫面 |
| FTB Chunks、Open Parties and Claims | 光子束遵守領地保護 |
| CC: Tweaked | 機器可作為周邊設備：`getStatus`、`getEnergy`、`getAngles`、`setAngles`、`getDiagnostics`；反射鏡另有 `getRedstoneSteps`、`setRedstoneSteps` |
| 任何 FE 模組 | 聚合器與活化器接收、對撞室提供標準 NeoForge 能量 |
| 任何管線或漏斗 | 光子活化器透過 NeoForge 標準物品介面，在你指定的面接收原料、送出成品 |

以上皆非必要模組。本指南本身使用 GuideME。

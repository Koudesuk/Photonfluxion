---
navigation:
  title: 糾纏鏡
  icon: photonfluxion:entangled_mirror
  parent: machines.md
  position: 35
item_ids:
  - photonfluxion:entangled_mirror
  - photonfluxion:entangled_photon_crystal
---

# 糾纏鏡

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:entangled_mirror" />
  <Block id="photonfluxion:entangled_mirror" x="2" p:facing="north" />
</GameScene>


兩面糾纏鏡共用一道光子束：射到其中一面正面的光子束，會從另一面的正面射出，距離不限，**跨維度也可以**。

## 糾纏光晶

<Row>
  <ItemImage id="photonfluxion:entangled_photon_crystal" scale="2" />
</Row>

兩面鏡子各放一顆同一對的**糾纏光晶**，就會互相連通。光晶無法用工作台合成：

1. 讓兩道聚合光子束在光子對撞室外交叉，使它們[互相湮滅](../mechanics/beams.md)。
2. 把**光子錠**與**終界珍珠**丟在相遇點 1.5 格內，然後退開：那裡會灼傷你。
3. 下一次噴出火花時，它們就會變成**一對新的光晶**，共兩顆。

光晶的物品說明會顯示它屬於哪一對。手持光晶右鍵點擊鏡子即可放入，空手Shift+右鍵點擊則會取出。
用扳手收回鏡子時光晶會留在裡面，破壞鏡子則會掉落光晶。

如果在[設定](../mechanics/configuration.md)中關閉了交叉光子束的湮滅，就無法製作光晶。

## 光子束

* 光子束會從另一面鏡子的正前方射出，光通量減少 **5%**。
* 射程從出口重新計算，與送出這道光子束的機器相同：已供電的聚合器就是 48 格。
* 每面鏡子一次只接收**一道光子束**。有多道時，請先用[光子聚合器](photon_condenser.md)合併。
* 兩個方向可以同時運作：每面鏡子都能一邊接收光子束，一邊射出另一面送來的光子束。
* 兩面鏡子都必須位於已載入的區塊。沒有連通的糾纏鏡就只是一面牆，需要接收端才會發射的機器會保留它們的光子。
* [光子分析儀](photon_analyzer.md)會順著光穿過這對鏡子，顯示供應另一面鏡子的機器；如果那一面離得很遠或在其他維度，
  則會放在自己的分頁中。

## 調整角度

轉動方式和[光學反射鏡](mirror.md)相同，射入的角度不影響輸出的光子束角度，只要打在正面就可以。

搭乘[乘光台](photon_rider.md)時，旅程會在糾纏鏡結束：光子束會繼續前進，乘客不會。

<RecipeFor id="photonfluxion:entangled_mirror" />

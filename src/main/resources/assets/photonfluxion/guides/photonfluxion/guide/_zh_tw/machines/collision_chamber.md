---
navigation:
  title: 光子對撞室
  icon: photonfluxion:collision_chamber
  parent: machines.md
  position: 40
item_ids:
  - photonfluxion:collision_chamber
---

# 光子對撞室

<GameScene zoom="2" interactive={true}>
  <Block id="photonfluxion:collision_chamber" x="1" y="1" z="1" />
  <BoxAnnotation min="0 0 0" max="3 3 3" color="transparent" />
</GameScene>

3x3x3 的發電機。物品會放出整個結構(點擊的方塊上方需要有 3x3x3 的空間)；破壞任何一部分都會拆掉整座對撞室，
並只掉落一個物品。

## 發電方式

* 只有**聚合光子束**才算數，弱光子束會被忽略。
* 光子束必須射中**接收器**，也就是中上方的多面晶體，從任何角度射入都可以。射中動力底座的光子束會被擋下；
  沒碰到模型的光子束會從空著的角落穿過去。
* **每一道光子束都會同時和其他所有光子束對撞。** 兩道光子束越接近迎面，對撞的光子越多；夾角小於直角(太接近平行)
  的兩道光子束彼此不會對撞。
* 一道光子束撞掉的光子，不能超過它自己帶的，也不能超過其他光子束朝它送來的，所以光子束強度一致時效果最好。
  加入光子束永遠不會讓產量下降，光子束數量也沒有上限。
* 每個對撞的光子產生 **2 FE**，沒有上限。詳細計算與範例請見[光子與能量計算](../mechanics/calculations.md)。
* 聚合光子束只能在這裡相遇：兩道聚合光子束若在其他地方交叉，會互相湮滅(請見[光子束](../mechanics/beams.md))。

## 能量輸出

內部可儲存 10,000,000 FE。儲存的能量會全部推入底部中央接口下方的方塊，線材也可以直接從接口抽取(沒有提取上限)。
滑鼠移到狀態畫面的能量槽上可看詳細資訊。

<RecipeFor id="photonfluxion:collision_chamber" />

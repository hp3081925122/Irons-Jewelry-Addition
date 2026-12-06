package com.hp.irons_jewelry_addition.salvage;

// 拆解返还小数处理策略：默认向下取整，同时支持向上取整与期望概率。
public enum SalvageRoundingMode {
    FLOOR,
    CEIL,
    PROBABILITY
}

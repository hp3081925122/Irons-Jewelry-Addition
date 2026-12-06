package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.item.book.buttons.GuideBookButton;

import java.util.List;

// 供普通包向原版指南书目录页追加章节按钮的桥接接口。
public interface TableOfContentsPageBridge {
    List<GuideBookButton> ija$getEntries();
}

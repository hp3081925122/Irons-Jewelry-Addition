package com.hp.irons_jewelry_addition.client.book;

import io.redspace.ironsjewelry.item.book.GuideBookState;

import java.util.List;

// 供普通包安全读取指南书章节列表、当前页对象并按页对象跳转的桥接接口。
public interface GuideBookStateBridge {
    List<GuideBookState.BookSection> ija$getSections();

    Object ija$getCurrentPageObject();

    boolean ija$navigateToObject(Object targetPage);
}

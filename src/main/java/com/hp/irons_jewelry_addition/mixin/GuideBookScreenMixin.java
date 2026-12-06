package com.hp.irons_jewelry_addition.mixin;

import com.hp.irons_jewelry_addition.client.book.AssemblerBookHelper;
import com.hp.irons_jewelry_addition.client.book.AssemblerInteractivePage;
import com.hp.irons_jewelry_addition.client.book.GuideBookScreenBridge;
import com.hp.irons_jewelry_addition.client.book.GuideBookStateBridge;
import com.hp.irons_jewelry_addition.client.book.PatternAssemblerPage;
import com.hp.irons_jewelry_addition.client.book.PatternPageBridge;
import io.redspace.ironsjewelry.core.data.PatternDefinition;
import io.redspace.ironsjewelry.item.book.GuideBookScreen;
import io.redspace.ironsjewelry.item.book.GuideBookState;
import io.redspace.ironsjewelry.item.book.buttons.GuideBookButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

// 扩展珠宝指南书主界面：注入「蓝图预组装」章节、原版 Patterns 页快捷跳转按钮以及预组装页交互事件。
@Mixin(GuideBookScreen.class)
public abstract class GuideBookScreenMixin extends Screen implements GuideBookScreenBridge {
    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Shadow
    GuideBookState bookState;

    @Shadow(remap = false)
    private void drawLine(GuiGraphicsExtractor graphics, int thickness, int startX, int startY, int endX, int endY, int startColor, int endColor) {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    private int generateTextColor(Identifier palette) {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    private List<GuideBookScreen.TableOfContentsPage> createTableOfContentsPages(
            Component title,
            List<Function<GuideBookScreen.TableOfContentsPage.EntryPreparation, GuideBookButton>> entries,
            int width
    ) {
        throw new AssertionError();
    }

    // 必须懒初始化：原类字段 createGuidebookState() 早于 Mixin 字段初始化执行。
    @Unique
    @Nullable
    private Map<Identifier, PatternAssemblerPage> ija$assemblerPages;

    protected GuideBookScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "createGuidebookState", at = @At("RETURN"), cancellable = true, remap = false)
    private void ija$appendAssemblerSection(CallbackInfoReturnable<GuideBookState> cir) {
        GuideBookState original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        GuideBookState extended = AssemblerBookHelper.appendAssemblerSection(
                (GuideBookScreen) (Object) this,
                this,
                original
        );
        cir.setReturnValue(extended);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void ija$renderOverlay(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Object current = ija$currentPage();
        if (current instanceof PatternPageBridge patternPage) {
            AssemblerBookHelper.renderPatternJumpButton(guiGraphics, this, patternPage, mouseX, mouseY);
        } else if (current instanceof AssemblerInteractivePage interactivePage) {
            interactivePage.ija$renderDeferredOverlay(guiGraphics, mouseX, mouseY, partialTick);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ija$onMouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        Object current = ija$currentPage();
        if (current instanceof AssemblerInteractivePage interactivePage) {
            if (interactivePage.ija$handleMouseClicked(event.x(), event.y(), event.button())) {
                cir.setReturnValue(true);
            }
        } else if (current instanceof PatternPageBridge patternPage) {
            if (AssemblerBookHelper.handlePatternJumpClick(this, patternPage, event.x(), event.y(), event.button())) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void ija$onMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
        Object current = ija$currentPage();
        if (current instanceof AssemblerInteractivePage interactivePage
                && interactivePage.ija$handleMouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        Object current = ija$currentPage();
        if (current instanceof AssemblerInteractivePage interactivePage
                && interactivePage.ija$handleMouseDragged(event.x(), event.y(), event.button(), dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        Object current = ija$currentPage();
        if (current instanceof AssemblerInteractivePage interactivePage
                && interactivePage.ija$handleMouseReleased(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseReleased(event);
    }

    @Unique
    @Nullable
    private Object ija$currentPage() {
        if (this.bookState instanceof GuideBookStateBridge stateBridge) {
            return stateBridge.ija$getCurrentPageObject();
        }
        return null;
    }

    @Override
    @Unique
    public int ija$getLeftPos() {
        return this.leftPos;
    }

    @Override
    @Unique
    public int ija$getTopPos() {
        return this.topPos;
    }

    @Override
    @Unique
    public GuideBookState ija$getBookState() {
        return this.bookState;
    }

    @Override
    @Unique
    public void ija$drawLine(GuiGraphicsExtractor graphics, int thickness, int startX, int startY, int endX, int endY, int startColor, int endColor) {
        this.drawLine(graphics, thickness, startX, startY, endX, endY, startColor, endColor);
    }

    @Override
    @Unique
    public int ija$generateTextColor(Identifier palette) {
        return this.generateTextColor(palette);
    }

    @Override
    @Unique
    public List<GuideBookScreen.TableOfContentsPage> ija$createTableOfContentsPages(
            Component title,
            List<Function<GuideBookScreen.TableOfContentsPage.EntryPreparation, GuideBookButton>> entries,
            int width
    ) {
        return this.createTableOfContentsPages(title, entries, width);
    }

    @Unique
    private Map<Identifier, PatternAssemblerPage> ija$getAssemblerPageMap() {
        if (this.ija$assemblerPages == null) {
            this.ija$assemblerPages = new HashMap<>();
        }
        return this.ija$assemblerPages;
    }

    @Override
    @Unique
    public void ija$registerAssemblerPage(Identifier patternId, PatternAssemblerPage page) {
        ija$getAssemblerPageMap().put(patternId, page);
    }

    @Override
    @Unique
    @Nullable
    public PatternAssemblerPage ija$getAssemblerPage(Holder<PatternDefinition> pattern) {
        if (pattern == null || pattern.unwrapKey().isEmpty()) {
            return null;
        }
        return ija$getAssemblerPageMap().get(pattern.unwrapKey().get().identifier());
    }
}

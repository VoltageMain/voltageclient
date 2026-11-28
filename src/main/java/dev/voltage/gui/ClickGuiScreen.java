package dev.voltage.gui;

import dev.voltage.api.events.HolyEventsTracker;
import dev.voltage.api.storages.ConfigStorage;
import dev.voltage.core.AccountManager;
import dev.voltage.core.ClientCore;
import dev.voltage.debug.OpenFrameDebugger;
import dev.voltage.gui.theme.Theme;
import dev.voltage.integrations.session.SessionInfo;
import dev.voltage.modules.Category;
import dev.voltage.modules.Module;
import dev.voltage.modules.impl.render.ItemReplacer;
import dev.voltage.modules.impl.render.SwordsData;
import dev.voltage.modules.impl.render.cosmetics.CosmeticCatalog;
import dev.voltage.modules.impl.render.cosmetics.CosmeticCategory;
import dev.voltage.modules.impl.render.cosmetics.CosmeticEntry;
import dev.voltage.modules.setting.ActionSetting;
import dev.voltage.modules.setting.BindSetting;
import dev.voltage.modules.setting.BooleanSetting;
import dev.voltage.modules.setting.ColorSetting;
import dev.voltage.modules.setting.ModeSetting;
import dev.voltage.modules.setting.MultiSetting;
import dev.voltage.modules.setting.Setting;
import dev.voltage.modules.setting.SliderSetting;
import dev.voltage.modules.setting.TextSetting;
import dev.voltage.render.Renderer2D;
import dev.voltage.render.anim.Animation;
import dev.voltage.render.anim.Easing;
import dev.voltage.render.anim.Motion;
import dev.voltage.render.color.ColorUtil;
import dev.voltage.render.font.FontAlign;
import dev.voltage.render.font.FontRenderer;
import dev.voltage.render.font.Fonts;
import dev.voltage.render.model.Sword3DModelRenderer;
import dev.voltage.utils.chat.ChatUtils;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class ClickGuiScreen extends Screen {
   public static float SCALE = 0.65F;
   private static final float WINDOW_W = 720.0F;
   private static final float WINDOW_H = 540.0F;
   private static final float WINDOW_RADIUS = 26.0F;
   private static final float SIDEBAR_W = 172.0F;
   private static final float TOP_H = 50.0F;
   private static final float PAD = 14.0F;
   private static final float GAP = 12.0F;
   private static final float DIVISION_TITLE_H = 20.0F;
   private static final float MODULE_ROW = 33.0F;
   private static final float SETTING_ROW = 26.0F;
   private static final float SLIDER_ROW = 34.0F;
   private static final int[] BLADE_COLOR_PALETTE = new int[]{
      -1,
      -1250068,
      -2763307,
      -4079167,
      -5395027,
      -6710887,
      -8026747,
      -9342607,
      -10658467,
      -12105913,
      -13421773,
      -16777216,
      -16762804,
      -16769446,
      -15465156,
      -13892294,
      -12777446,
      -10680317,
      -10937344,
      -10996992,
      -10994175,
      -10067456,
      -11513086,
      -14271475,
      -16626074,
      -16699013,
      -15005103,
      -12186789,
      -11268570,
      -8318976,
      -8640256,
      -8697087,
      -8890112,
      -7437054,
      -9538293,
      -13019365,
      -16683377,
      -16629334,
      -13694598,
      -10413699,
      -8840646,
      -4974336,
      -5489152,
      -5674493,
      -5931772,
      -3884544,
      -6445555,
      -11699932,
      -16610377,
      -16558374,
      -12904556,
      -8773730,
      -6740911,
      -2022656,
      -2469376,
      -2915323,
      -2843390,
      -463872,
      -4009960,
      -10183370,
      -16736041,
      -16621314,
      -11722318,
      -6739010,
      -4706467,
      -49133,
      -104190,
      -21247,
      -145661,
      -1217,
      -2495175,
      -8996032,
      -16529668,
      -12810497,
      -10604310,
      -4179726,
      -1688453,
      -40367,
      -96694,
      -19904,
      -13507,
      -67987,
      -1773466,
      -6696094,
      -11479303,
      -9000705,
      -7974658,
      -2992129,
      -1019492,
      -95103,
      -22914,
      -14217,
      -9863,
      -198254,
      -1314415,
      -5120632,
      -7085313,
      -5716225,
      -5141508,
      -1993474,
      -744257,
      -19024,
      -146004,
      -9814,
      -138330,
      -840,
      -854343,
      -3348297,
      -3411713,
      -2825217,
      -2307585,
      -1062659,
      -470305,
      -140584,
      -73001,
      -201517,
      -3371,
      -1315,
      -590885,
      -2036011
   };
   private static final float OPTION_ROW = 20.0F;
   private static final float PICKER_H = 48.0F;
   private static final float SETTINGS_MIN_H = 72.0F;
   private static final float SETTINGS_MAX_H = 280.0F;
   private static final float SETTINGS_BOTTOM_PAD = 10.0F;
   private static final int MODULE_PANEL = ColorUtil.rgba(255, 255, 255, 14);
   private static final float TOGGLE_W = 23.0F;
   private static final float TOGGLE_H = 15.0F;
   private static final int MAX_CONFIG_NAME_CODE_POINTS = 16;
   private static final long OPEN_ANIMATION_NANOS = 320000000L;
   private static final long CLOSE_ANIMATION_NANOS = 240000000L;
   private final Animation contentAppear = new Animation(0.0F);
   private final Animation categoryIndicator = new Animation(0.0F);
   private final Animation categoryFade = new Animation(0.0F);
   private final Map<String, Animation> animations = new HashMap<>();
   private final Map<String, String> sliderTextCache = new HashMap<>();
   private final Set<Module> expandedModules = new HashSet<>();
   private final Set<MultiSetting> expandedMultis = new HashSet<>();
   private final Set<ModeSetting> expandedModes = new HashSet<>();
   private final List<ClickGuiScreen.Slot> slots = new ArrayList<>();
   @Nullable
   private ModeSetting activeModeDropdown;
   @Nullable
   private ClickGuiScreen.Rect activeModeAnchor;
   @Nullable
   private MultiSetting activeMultiDropdown;
   @Nullable
   private ClickGuiScreen.Rect activeMultiAnchor;
   private ColorSetting activeColorPicker;
   @Nullable
   private ColorSetting closingColorPicker;
   @Nullable
   private ColorSetting previousFramePicker;
   private final ColorSetting customAccentColor = new ColorSetting("Accent", "", ClientSettings.customAccentColor());
   private float colorPickerX;
   private float colorPickerY;
   public static Category lastSelectedCategory = Category.VISUALS;
   public static boolean lastShowAccounts = false;
   public static boolean lastShowConfigs = false;
   private Category selected = Category.VISUALS;
   private CosmeticCategory cosmeticTab;
   private float cosmeticPreviewYaw = 25.0F;
   private boolean draggingCosmeticPreview;
   @Nullable
   private ClickGuiScreen.Rect cosmeticPreviewRect;
   private String search = "";
   private float scroll;
   private float scrollTarget;
   private float sidebarScroll;
   private float sidebarScrollTarget;
   private boolean showAccounts = false;
   private boolean addingAccount = false;
   private String newAccountName = "";
   private boolean showConfigs = false;
   private boolean addingConfig = false;
   private String newConfigName = "";
   private boolean configDropdownOpen;
   private boolean accountDropdownOpen;
   @Nullable
   private ClickGuiScreen.Rect accountDropdownAnchor;
   private float accountDropdownScroll;
   private float contentHeight;
   private float contentViewHeight;
   private float frameAlpha = 1.0F;
   private float winX;
   private float winY;
   private float winW;
   private float winH;
   @Nullable
   private SliderSetting draggingSlider;
   private ClickGuiScreen.Rect draggingSliderRect = new ClickGuiScreen.Rect(0.0F, 0.0F, 0.0F, 0.0F);
   @Nullable
   private ColorSetting draggingColor;
   private int draggingColorMode;
   private ClickGuiScreen.Rect draggingColorRect = new ClickGuiScreen.Rect(0.0F, 0.0F, 0.0F, 0.0F);
   @Nullable
   private BindSetting listeningBind;
   @Nullable
   private TextSetting listeningText;
   @Nullable
   private Module listeningModuleBind;
   @Nullable
   private Module activeSettingsModule;
   private final Animation settingsOpen = new Animation(0.0F);
   private float settingsWinX = -1.0F;
   private float settingsWinY = -1.0F;
   private float targetFinalWinX = -1.0F;
   private float targetFinalWinY = -1.0F;
   private float targetSettingsWinX = -1.0F;
   private float targetSettingsWinY = -1.0F;
   private float smoothDragX = -1.0F;
   private float smoothDragY = -1.0F;
   private float origSettingsWinX = -1.0F;
   private float origSettingsWinY = -1.0F;
   private final Animation dragFade = new Animation(0.0F);
   private final float settingsWinW = 230.0F;
   private float settingsWinH = 160.0F;
   private float settingsScroll;
   private float settingsScrollTarget;
   private boolean draggingSettings;
   private int draggingAppSlider;
   private float dragSettingsOffsetX;
   private boolean languageMenuOpen;
   private boolean performanceMenuOpen;
   @Nullable
   private ClickGuiScreen.Rect performanceMenuAnchor;
   private final Animation languageMenuAnimation = new Animation(0.0F);
   private final Animation performanceMenuAnimation = new Animation(0.0F);
   private float dragSettingsOffsetY;
   private boolean restoredLastAccount;
   private float openProgress;
   private float transitionFrom;
   private float transitionTarget = 1.0F;
   private long transitionStartedNanos = System.nanoTime();
   private long transitionDurationNanos = 320000000L;
   private boolean closing;
   private boolean closeCommitted;
   private float categoryDirection = 1.0F;
   private long mainScrollActivityNanos;
   private long settingsScrollActivityNanos;
   public final QuickSearchModal quickSearchModal = new QuickSearchModal(this);

    public ClickGuiScreen() {
      super(Component.literal("Voltage Client"));
      this.selected = resolveLastCategory();
      lastSelectedCategory = this.selected;
      this.categoryIndicator.set(this.getCategoryYOffset(this.selected));
      SessionInfo.refresh();
      OpenFrameDebugger.onGuiOpen();
   }

   /**
    * Категория, на которой открывать GUI: последняя сохранённая в ui-settings.
    * Раньше поле lastSelectedCategory нигде не обновлялось, поэтому всегда были Визуалы.
    */
   private static Category resolveLastCategory() {
      String name = ClientSettings.lastCategory();
      if (name != null) {
         for (Category category : Category.values()) {
            if (category.name().equalsIgnoreCase(name) && category != Category.SETTINGS) {
               return category;
            }
         }
      }

      return Category.VISUALS;
   }

   private void rememberCategory() {
      if (this.selected == Category.SETTINGS) {
         return;
      }

      lastSelectedCategory = this.selected;
      ClientSettings.setLastCategory(this.selected.name());
      ClientSettings.save();
   }

   public void openModuleSettings(Module module) {
      this.selected = module.category();
      lastSelectedCategory = this.selected;
      this.showAccounts = false;
      this.showConfigs = false;
      this.search = "";
      this.scroll = 0.0F;
      this.scrollTarget = 0.0F;
      this.categoryFade.set(0.0F);
      float spawnX = this.winX + 172.0F + 150.0F;
      float spawnY = this.winY + 50.0F + 100.0F;
      this.openOrToggleSettings(module, spawnX, spawnY);
   }

   private float updateOpenProgress() {
      if (this.transitionDurationNanos <= 0L) {
         this.openProgress = this.transitionTarget;
         return this.openProgress;
      } else {
         float time = Math.min(1.0F, Math.max(0.0F, (float)(System.nanoTime() - this.transitionStartedNanos) / (float)this.transitionDurationNanos));
         float eased = this.closing ? time * time : 1.0F - (1.0F - time) * (1.0F - time);
         this.openProgress = this.transitionFrom + (this.transitionTarget - this.transitionFrom) * eased;
         return this.openProgress;
      }
   }

   private void beginCloseAnimation() {
      if (!this.closing && !this.closeCommitted) {
         this.updateOpenProgress();
         this.closing = true;
         this.transitionFrom = this.openProgress;
         this.transitionTarget = 0.0F;
         this.transitionStartedNanos = System.nanoTime();
         this.transitionDurationNanos = 240000000L;
         this.draggingSettings = false;
         this.draggingAppSlider = 0;
         this.draggingSlider = null;
         this.draggingColor = null;
         this.draggingColorMode = 0;
         this.quickSearchModal.close();
      }
   }

   public void onClose() {
      this.rememberCategory();
      this.beginCloseAnimation();
   }

   public boolean isPauseScreen() {
      return false;
   }

   public boolean isInGameUi() {
      return Minecraft.getInstance().level != null;
   }

   public static boolean isOverlayBackdropFrozen() {
      return Minecraft.getInstance().gui.screen() instanceof ClickGuiScreen gui
         && (
            gui.activeSettingsModule != null
               || gui.activeColorPicker != null
               || gui.addingConfig
               || gui.configDropdownOpen
               || gui.accountDropdownOpen
               || gui.languageMenuOpen
               || gui.performanceMenuOpen
               || gui.quickSearchModal.isActive()
         );
   }

   public static boolean isOccludedByWindow(float screenX, float screenY) {
      return isOccludedByWindow(screenX, screenY, 0.0F, 0.0F);
   }

   public static boolean isOccludedByWindow(float screenX, float screenY, float width, float height) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.gui != null && mc.gui.screen() instanceof ClickGuiScreen gui) {
         float var15 = gui.winX * SCALE;
         float realWinY = gui.winY * SCALE;
         float realWinW = gui.winW * SCALE;
         float realWinH = gui.winH * SCALE;
         float margin = 5.0F;
         float winLeft = var15 - margin;
         float winTop = realWinY - margin;
         float winRight = var15 + realWinW + margin;
         float winBottom = realWinY + realWinH + margin;
         return screenX + width >= winLeft && screenX <= winRight && screenY + height >= winTop && screenY <= winBottom;
      } else {
         return false;
      }
   }

   public float worldWindowX() {
      return this.winX * SCALE;
   }

   public float worldWindowY() {
      return this.winY * SCALE;
   }

   public float worldWindowW() {
      return this.winW * SCALE;
   }

   public float worldWindowH() {
      return this.winH * SCALE;
   }

   protected void extractBlurredBackground(GuiGraphicsExtractor graphics) {
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      if (Minecraft.getInstance().level == null) {
         super.extractBackground(graphics, mouseX, mouseY, partialTick);
      }
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      float appear = this.updateOpenProgress();
      if (this.closing && appear <= 0.001F) {
         this.closeCommitted = true;
         super.onClose();
      } else {
         if (!this.restoredLastAccount) {
            AccountManager.INSTANCE.synchronizeWithIas();
            AccountManager.INSTANCE.restoreLastUsed();
            this.restoredLastAccount = true;
         }

         Renderer2D renderer = new Renderer2D(graphics, SCALE);
         this.slots.clear();
         float contentAppear = Easing.outCubic(Math.min(1.0F, Math.max(0.0F, (appear - 0.08F) / 0.92F)));
         this.frameAlpha = appear;
         this.updateScrollPhysics();
         float scaledWidth = this.width / SCALE;
         float scaledHeight = this.height / SCALE;
         this.winW = Math.min(720.0F, scaledWidth - 44.0F);
         this.winH = Math.min(540.0F, scaledHeight - 44.0F);
         if (!this.closing) {
            float breathe = 0.984F + 0.016F * Easing.outBack(appear);
            float newW = this.winW * breathe;
            float newH = this.winH * breathe;
            this.winX = (scaledWidth - newW) * 0.5F;
            float restingWinY = (scaledHeight - newH) * 0.5F;
            this.winY = restingWinY + (1.0F - Easing.outBack(appear)) * 22.0F;
            this.winW = newW;
            this.winH = newH;
         } else {
            this.winX = (scaledWidth - this.winW) * 0.5F;
            this.winY = (scaledHeight - this.winH) * 0.5F + (1.0F - appear) * 22.0F;
         }

         int windowBg = ColorUtil.multiplyAlpha(Theme.WINDOW, appear);
         if (Minecraft.getInstance().level != null && !ClientSettings.fpsBoost()) {
            float settle = this.closing ? appear : Easing.outCubic(Math.min(1.0F, appear * 1.25F));
            float blurNow = Math.max(4.0F, ClientSettings.blurStrength() * (1.0F + 1.15F * (1.0F - settle)));
            renderer.superellipseBlur(this.winX, this.winY, this.winW, this.winH, 26.0F, blurNow, windowBg);
         } else {
            renderer.superellipse(this.winX, this.winY, this.winW, this.winH, 26.0F, windowBg);
         }

         int themeTint = ColorUtil.multiplyAlpha(Theme.ACCENT, 0.04F * appear);
         renderer.superellipse(this.winX, this.winY, this.winW, this.winH, 26.0F, this.alpha(themeTint));
         this.drawSidebarSurface(renderer);
         if (!this.closing && appear > 0.12F && appear < 0.97F) {
            float sweepT = Easing.outCubic(Easing.clamp01((appear - 0.12F) / 0.72F));
            float sheen = (float)Math.sin(Math.PI * sweepT);
            float sweepX = this.winX + 18.0F + (this.winW - 156.0F) * sweepT;
            renderer.verticalGradient(
               sweepX,
               this.winY + 1.5F,
               120.0F,
               2.5F,
               1.2F,
               this.alpha(ColorUtil.rgba(255, 255, 255, 0)),
               this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(34.0F * sheen)))
            );
         }

         int hairline = this.alpha(ColorUtil.rgba(255, 255, 255, 13));
         int hairlineSoft = this.alpha(ColorUtil.rgba(0, 0, 0, 46));
         renderer.rect(this.winX + 172.0F, this.winY + 2.0F, 1.0F, this.winH - 4.0F, hairlineSoft);
         renderer.rect(this.winX + 172.0F + 1.0F, this.winY + 2.0F, 1.0F, this.winH - 4.0F, hairline);
         renderer.rect(this.winX + 172.0F + 2.0F, this.winY + 50.0F, this.winW - 172.0F - 3.0F, 1.0F, hairlineSoft);
         renderer.rect(this.winX + 172.0F + 2.0F, this.winY + 50.0F + 1.0F, this.winW - 172.0F - 3.0F, 1.0F, hairline);
         int scaledMouseX = Math.round(mouseX / SCALE);
         int scaledMouseY = Math.round(mouseY / SCALE);
         if (this.activeSettingsModule == null && !this.quickSearchModal.isActive()) {
            this.drawSidebar(renderer, scaledMouseX, scaledMouseY, appear);
            this.drawTopBar(renderer, scaledMouseX, scaledMouseY, appear);
            this.drawContent(renderer, scaledMouseX, scaledMouseY, contentAppear);
         } else {
            this.drawSidebar(renderer, -999, -999, appear);
            this.drawTopBar(renderer, -999, -999, appear);
            this.drawContent(renderer, -999, -999, contentAppear);
         }

         this.drawConfigPicker(renderer, scaledMouseX, scaledMouseY);
         if (this.addingConfig) {
            this.drawConfigCreateDialog(renderer, scaledMouseX, scaledMouseY);
         }

         float languageMenuRaw = this.languageMenuAnimation.update(this.languageMenuOpen ? 1.0F : 0.0F, 14.0F);
         float performanceMenuRaw = this.performanceMenuAnimation.update(this.performanceMenuOpen ? 1.0F : 0.0F, 14.0F);
         float languageMenuValue = Easing.outExpo(languageMenuRaw);
         float performanceMenuValue = Easing.outExpo(performanceMenuRaw);
         if (this.selected == Category.SETTINGS && performanceMenuValue > 0.01F) {
            ClickGuiScreen.Rect anchor = this.performanceMenuAnchor != null
               ? this.performanceMenuAnchor
               : new ClickGuiScreen.Rect(this.winX + this.winW - 106.0F, this.winY + 11.0F, 92.0F, 27.0F);
            this.drawPerformanceMenu(renderer, anchor, scaledMouseX, scaledMouseY, performanceMenuValue, performanceMenuRaw);
         }

         if (this.selected == Category.SETTINGS && languageMenuValue > 0.01F) {
            float contentX = this.winX + 172.0F;
            float cardW = (this.winW - 172.0F - 40.0F) * 0.5F;
            this.drawLanguageMenu(
               renderer,
               new ClickGuiScreen.Rect(contentX + 14.0F + cardW - 92.0F, this.winY + 50.0F + 92.0F, 80.0F, 20.0F),
               scaledMouseX,
               scaledMouseY,
               languageMenuValue,
               languageMenuRaw
            );
         }

         if (this.targetFinalWinX != -1.0F) {
            this.settingsWinX = this.settingsWinX + (this.targetFinalWinX - this.settingsWinX) * 0.28F;
            this.settingsWinY = this.settingsWinY + (this.targetFinalWinY - this.settingsWinY) * 0.28F;
         }

         if (this.smoothDragX == -1.0F) {
            this.smoothDragX = this.targetSettingsWinX;
            this.smoothDragY = this.targetSettingsWinY;
         } else {
            this.smoothDragX = this.smoothDragX + (this.targetSettingsWinX - this.smoothDragX) * 0.35F;
            this.smoothDragY = this.smoothDragY + (this.targetSettingsWinY - this.smoothDragY) * 0.35F;
         }

         float dragProgress = this.dragFade.update(this.draggingSettings ? 1.0F : 0.0F, 14.0F);
         if (this.activeSettingsModule != null || this.settingsOpen.value() > 0.01F) {
            float openVal = Easing.outCubic(this.settingsOpen.update(this.activeSettingsModule != null ? 1.0F : 0.0F, 16.0F));
            if (openVal > 0.01F) {
               int overlayColor = ColorUtil.rgba(0, 0, 0, Math.round(54.0F * openVal));
               renderer.superellipse(this.winX, this.winY, this.winW, this.winH, 26.0F, this.alpha(overlayColor));
               this.drawSettingsWindow(renderer, scaledMouseX, scaledMouseY, openVal);
               if (dragProgress > 0.01F) {
                  this.drawSettingsDragPreview(renderer, scaledMouseX, scaledMouseY, openVal * dragProgress);
               }
            }
         }

         if (this.activeSettingsModule != null) {
            if (this.activeModeDropdown != null) {
               this.drawModeDropdownPopover(renderer, this.activeModeDropdown, this.activeModeAnchor, scaledMouseX, scaledMouseY);
            }

            if (this.activeMultiDropdown != null) {
               this.drawMultiDropdownPopover(renderer, this.activeMultiDropdown, this.activeMultiAnchor, scaledMouseX, scaledMouseY);
            }
         } else {
            this.activeModeDropdown = null;
            this.activeModeAnchor = null;
            this.activeMultiDropdown = null;
            this.activeMultiAnchor = null;
         }

         if (this.activeColorPicker != null) {
            this.closingColorPicker = null;
            this.drawColorPickerPopup(renderer, this.activeColorPicker, this.colorPickerX, this.colorPickerY, scaledMouseX, scaledMouseY, 1.0F, true);
         } else if (this.previousFramePicker != null) {
            this.closingColorPicker = this.previousFramePicker;
         }

         this.previousFramePicker = this.activeColorPicker;
         if (this.closingColorPicker != null && this.activeColorPicker == null) {
            if (this.anim("color_picker_open").value() > 0.03F) {
               this.drawColorPickerPopup(renderer, this.closingColorPicker, this.colorPickerX, this.colorPickerY, -999, -999, 0.0F, false);
            } else {
               this.closingColorPicker = null;
            }
         }

         if (this.quickSearchModal.isActive()) {
            float searchFade = this.quickSearchModal.fade();
            int searchDim = ColorUtil.rgba(0, 0, 0, Math.round(46.0F * searchFade));
            renderer.superellipse(this.winX, this.winY, this.winW, this.winH, 26.0F, this.alpha(searchDim));
         }

         this.quickSearchModal.render(renderer, this.winX, this.winY, this.winW, this.winH, scaledMouseX, scaledMouseY, scaledWidth, scaledHeight, partialTick);
      }
   }

   private Animation anim(String key) {
      return this.animations.computeIfAbsent(key, ignored -> new Animation(0.0F));
   }

   private void updateScrollPhysics() {
      long now = System.nanoTime();
      this.scroll = this.scroll + (this.scrollTarget - this.scroll) * 0.32F;
      if (this.contentViewHeight > 1.0F && Math.abs(this.scrollTarget - this.scroll) > 0.4F) {
         this.mainScrollActivityNanos = now;
      }

      float maxMain = Math.max(0.0F, this.contentHeight - this.contentViewHeight);
      if (this.scrollTarget < 0.0F) {
         this.scrollTarget = this.scrollTarget + (0.0F - this.scrollTarget) * 0.16F;
      } else if (this.scrollTarget > maxMain) {
         this.scrollTarget = this.scrollTarget + (maxMain - this.scrollTarget) * 0.16F;
      }

      this.settingsScroll = this.settingsScroll + (this.settingsScrollTarget - this.settingsScroll) * 0.34F;
      if (Math.abs(this.settingsScrollTarget - this.settingsScroll) > 0.35F) {
         this.settingsScrollActivityNanos = now;
      }

      float maxSettings = this.activeSettingsModule != null
         ? Math.max(0.0F, this.measureSettingsContentHeight(this.activeSettingsModule) - this.settingsViewportHeight())
         : 0.0F;
      if (this.settingsScrollTarget < 0.0F) {
         this.settingsScrollTarget = this.settingsScrollTarget + (0.0F - this.settingsScrollTarget) * 0.16F;
      } else if (this.settingsScrollTarget > maxSettings) {
         this.settingsScrollTarget = this.settingsScrollTarget + (maxSettings - this.settingsScrollTarget) * 0.16F;
      }

      this.sidebarScroll = this.sidebarScroll + (this.sidebarScrollTarget - this.sidebarScroll) * 0.32F;
   }

   private void impulse(String key) {
      this.anim(key).set(1.0F);
   }

   private float impulseValue(String key) {
      return this.anim(key).update(0.0F, 8.5F);
   }

   private static ClickGuiScreen.Rect deflated(ClickGuiScreen.Rect rect, float amount) {
      return new ClickGuiScreen.Rect(rect.x() + amount, rect.y() + amount, Math.max(1.0F, rect.w() - amount * 2.0F), Math.max(1.0F, rect.h() - amount * 2.0F));
   }

   private void drawSidebarSurface(Renderer2D renderer) {
      int sidebarTint = this.alpha(ColorUtil.rgba(14, 15, 24, 38));
      renderer.roundedLeft(this.winX, this.winY, 172.0F, this.winH, 26.0F, sidebarTint);
   }

   private FontRenderer configNameFont(String value) {
      int i = 0;

      while (i < value.length()) {
         int codePoint = Character.codePointAt(value, i);
         if (codePoint >= 126976) {
            return Fonts.EMOJI;
         }

         i += Character.charCount(codePoint);
      }

      return Fonts.REGULAR;
   }

   private float getCategoryYOffset(Category category) {
      float y = 26.0F;
      Category[] values = Category.values();

      for (Category cat : values) {
         if (cat == category) {
            break;
         }

         y += 32.0F;
         if (cat.ordinal() < values.length - 1 && !cat.section().equals(values[cat.ordinal() + 1].section())) {
            y += 34.0F;
         }
      }

      return y;
   }

   private void drawSidebar(Renderer2D renderer, int mouseX, int mouseY, float appear) {
      float logoSize = 30.0F * (0.88F + 0.12F * Easing.outBack(appear));
      float logoX = this.winX + 86.0F - Fonts.LOGO.width("A", logoSize) * 0.5F;
      this.text(
         renderer,
         Fonts.LOGO,
         "A",
         logoX,
         this.winY + 28.0F + (1.0F - appear) * -7.0F,
         logoSize,
         this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, Math.min(1.0F, appear * 1.6F)))
      );
      float accountTop = this.winY + this.winH - 58.0F;
      float startY = this.winY + 66.0F;
      float scissorY = this.winY + 52.0F;
      float scissorH = accountTop - 6.0F - scissorY;
      if (scissorH > 0.5F) {
         renderer.pushScissor(this.winX + 10.0F, scissorY, 152.0F, scissorH);
      }

      this.text(renderer, Fonts.REGULAR, this.label("Main", "Главное"), this.winX + 24.0F, startY + 1.5F - this.sidebarScroll, 9.0F, Theme.TEXT_MUTED);
      Category[] categories = Category.values();
      float indicatorOffset = this.categoryIndicator.spring(this.getCategoryYOffset(this.selected), 185.0F, 19.0F);
      float indicatorY = startY + indicatorOffset - 15.0F - this.sidebarScroll;
      float pillSpeed = Math.abs(this.categoryIndicator.getVelocity());
      float pillX = this.winX + 12.0F;
      float pillW = 148.0F;
      renderer.superellipseBlur(
         pillX,
         indicatorY,
         pillW,
         30.0F,
         15.0F,
         Math.max(6.0F, ClientSettings.blurStrength() * 0.55F),
         this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, 0.12F))
      );
      renderer.superellipse(pillX, indicatorY, pillW, 30.0F, 15.0F, this.alpha(ColorUtil.rgba(255, 255, 255, 18)));
      if (pillSpeed > 1.5F) {
         renderer.superellipseOutline(
            pillX, indicatorY, pillW, 30.0F, 15.0F, 1.2F, this.alpha(ColorUtil.rgba(255, 255, 255, Math.min(70, Math.round(pillSpeed * 7.0F))))
         );
      }

      for (int i = 0; i < categories.length; i++) {
         Category category = categories[i];
         float y = startY + this.getCategoryYOffset(category) - this.sidebarScroll;
         if (i > 0 && !category.section().equals(categories[i - 1].section())) {
            String secTitle = "Управление".equalsIgnoreCase(category.section()) ? this.label("Management", "Управление") : this.label("Main", "Главное");
            this.text(renderer, Fonts.REGULAR, secTitle, this.winX + 24.0F, y - 23.0F, 9.0F, Theme.TEXT_MUTED);
         }

         ClickGuiScreen.Rect rect = new ClickGuiScreen.Rect(this.winX + 12.0F, y - 15.0F, 148.0F, 30.0F);
         boolean active = category == this.selected;
         float hoverValue = this.anim("cat:" + category.name()).update(rect.contains(mouseX, mouseY) && !active ? 1.0F : 0.0F, 16.0F);
         if (hoverValue > 0.01F) {
            float slideW = rect.w() * (0.55F + 0.45F * Easing.outCubic(hoverValue));
            renderer.superellipse(rect.x(), rect.y(), slideW, rect.h(), 15.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, 0.07F * hoverValue)));
         }

         float activeValue = this.anim("cat_act:" + category.name()).spring(active ? 1.0F : 0.0F, 260.0F, 22.0F);
         int iconColor = this.alpha(
            ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_SECONDARY, hoverValue), Theme.ACCENT, Easing.clamp01(activeValue))
         );
         this.drawCategoryIcon(renderer, category, this.winX + 24.0F + hoverValue * 1.5F, y, iconColor, 1.0F + Easing.clamp01(activeValue) * 0.09F);
         FontRenderer categoryFont = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? Fonts.REGULAR : Fonts.MEDIUM;
         String catName = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? category.displayName() : this.getCategoryEnglishName(category);
         int textColor = this.alpha(ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, hoverValue), -1, Easing.clamp01(activeValue)));
         this.text(renderer, categoryFont, catName, this.winX + 46.0F + hoverValue * 2.6F, y, 11.0F, textColor);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CATEGORY, rect, category, null));
      }

      if (scissorH > 0.5F) {
         renderer.popScissor();
      }

      ClickGuiScreen.Rect sessionRect = new ClickGuiScreen.Rect(this.winX + 8.0F, accountTop, 156.0F, 48.0F);
      boolean sessionHover = sessionRect.contains(mouseX, mouseY);
      float sessionHoverAnim = this.anim("session_card").update(sessionHover ? 1.0F : 0.0F, 16.0F);
      if (sessionHoverAnim > 0.01F) {
         renderer.superellipse(
            sessionRect.x(),
            sessionRect.y(),
            sessionRect.w(),
            sessionRect.h(),
            14.0F,
            this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(11.0F * sessionHoverAnim)))
         );
      }

      renderer.image("ava/ava.png", this.winX + 16.0F, accountTop + 10.0F, 28.0F, 28.0F, this.alpha(-1));
      String sessionName = SessionInfo.displayUsername();
      float nameX = this.winX + 52.0F;
      float nameMaxW = 90.0F;
      renderer.pushScissor(nameX - 1.0F, accountTop + 8.0F, nameMaxW + 1.0F, 20.0F);
      this.text(renderer, Fonts.MEDIUM, sessionName, nameX, accountTop + 16.0F, 9.5F, Theme.TEXT_PRIMARY);
      renderer.popScissor();
      this.text(renderer, Fonts.REGULAR, this.subscriptionLabel(), nameX, accountTop + 28.0F, 7.5F, Theme.TEXT_MUTED);
      this.text(
         renderer,
         Fonts.MEDIUM,
         ">",
         this.winX + 172.0F - 22.0F + sessionHoverAnim * 2.0F,
         accountTop + 22.0F,
         10.0F,
         this.alpha(ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, sessionHoverAnim))
      );
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, sessionRect, "accounts", null));
   }

   private String subscriptionLabel() {
      int days = SessionInfo.daysLeft();
      if (days < 0) {
         return this.label("session unavailable", "сессия недоступна");
      }

      LocalDate expires = LocalDate.now().plusDays(Math.max(0, days));
      return ClientSettings.language() == ClientSettings.Language.RUSSIAN
         ? "до " + expires.format(DateTimeFormatter.ofPattern("d MMMM", new Locale("ru")))
         : "until " + expires.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH));
   }

   private void drawConfigPicker(Renderer2D renderer, int mouseX, int mouseY) {
      float controlY = this.winY + 11.0F;
      ClickGuiScreen.Rect control = new ClickGuiScreen.Rect(this.winX + 172.0F + 14.0F, controlY, 148.0F, 27.0F);
      boolean hover = control.contains(mouseX, mouseY);
      float hoverAnim = this.anim("cfg_picker_hov").update(!hover && !this.configDropdownOpen ? 0.0F : 1.0F, 14.0F);
      float pressAnim = this.impulseValue("press:cfgbtn");
      ClickGuiScreen.Rect pressedControl = deflated(control, pressAnim * 1.4F);
      renderer.rounded(
         pressedControl.x(),
         pressedControl.y(),
         pressedControl.w(),
         pressedControl.h(),
         8.0F,
         this.alpha(
            ColorUtil.lerp(
               ColorUtil.lerp(ColorUtil.rgba(255, 255, 255, 8), ColorUtil.rgba(255, 255, 255, 20), hoverAnim), ColorUtil.rgba(0, 0, 0, 60), pressAnim
            )
         )
      );
      this.drawConfigGlyph(
         renderer,
         pressedControl.x() + 15.0F,
         pressedControl.y() + pressedControl.h() * 0.5F,
         this.alpha(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, hoverAnim))
      );
      String active = ClientCore.INSTANCE.configStorage().getActiveConfig();
      String name = active != null && !active.isBlank() ? active : "Unnamed";
      this.text(
         renderer,
         this.configNameFont(name),
         this.clip(name, 9.5F, pressedControl.w() - 48.0F),
         pressedControl.x() + 26.0F,
         pressedControl.y() + 13.5F + pressAnim * 0.6F,
         9.5F,
         Theme.TEXT_PRIMARY
      );
      float caretCfgFlip = this.anim("caret_cfg").spring(this.configDropdownOpen ? 1.0F : 0.0F, 320.0F, 26.0F);
      this.drawTinyCaret(
         renderer,
         pressedControl.x() + pressedControl.w() - 14.0F,
         pressedControl.y() + 13.0F + pressAnim * 0.6F,
         Theme.TEXT_MUTED,
         Easing.clamp01(caretCfgFlip)
      );
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, control, "config_toggle", null));
      if (this.addingAccount) {
         this.drawAccountAddDialog(renderer, mouseX, mouseY);
      }

      float menuRaw = this.anim("config_dropdown").update(this.configDropdownOpen ? 1.0F : 0.0F, 14.0F);
      float menuOpen = Easing.outExpo(menuRaw);
      if (!(menuOpen < 0.01F)) {
         List<ConfigStorage.Config> configs = ClientCore.INSTANCE.configStorage().listConfigs();
         int visible = Math.min(configs.size(), 5);
         float popupH = (61.0F + Math.max(1, visible) * 25.0F) * menuOpen;
         float popupY = control.y() + control.h() + 6.0F;
         float popupX = control.x() - 4.0F;
         float popupW = 184.0F;
         if (!(popupH < 2.0F)) {
            int popupTint = this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(10, 11, 14, 242), menuOpen));
            renderer.overlayBlurRect(popupX, popupY, popupW, popupH, 8.0F, 8.0F, popupTint);
            renderer.pushScissor(popupX, popupY, popupW, popupH);
            float headerReveal = Easing.outCubic(Motion.reveal(menuRaw, 0.05F, 0.4F));
            int headerFade = Math.round(255.0F * headerReveal);
            this.text(
               renderer,
               Fonts.MEDIUM,
               "Presets",
               popupX + 10.0F,
               popupY + 12.0F + (1.0F - headerReveal) * 4.0F,
               9.0F,
               this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, headerFade / 255.0F))
            );
            renderer.rounded(popupX + 7.0F, popupY + 23.0F, popupW - 14.0F, 22.0F, 5.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.FIELD, menuOpen)));
            this.text(renderer, Fonts.REGULAR, "Search", popupX + 15.0F, popupY + 34.0F, 8.5F, this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, menuOpen)));
            ClickGuiScreen.Rect create = new ClickGuiScreen.Rect(popupX + popupW - 27.0F, popupY + 3.0F, 22.0F, 18.0F);
            boolean createHover = create.contains(mouseX, mouseY);
            float createSpring = this.anim("cfg_add_plus").spring(createHover ? 1.0F : 0.0F, 320.0F, 26.0F);
            this.text(
               renderer,
               Fonts.MEDIUM,
               "+",
               create.x() + 7.0F,
               create.y() + 9.0F,
               13.0F * (1.0F + Easing.clamp01(createSpring) * 0.18F),
               this.alpha(ColorUtil.multiplyAlpha(createHover ? Theme.ACCENT : Theme.TEXT_SECONDARY, menuOpen))
            );
            if (this.configDropdownOpen) {
               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, create, "add_config", null));
            }

            if (configs.isEmpty()) {
               this.text(
                  renderer,
                  Fonts.REGULAR,
                  "No saved configs",
                  popupX + 10.0F,
                  popupY + 56.0F,
                  8.5F,
                  this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, menuOpen))
               );
               renderer.popScissor();
            } else {
               for (int i = 0; i < visible; i++) {
                  ConfigStorage.Config config = configs.get(i);
                  float rowReveal = Easing.outCubic(Motion.revealIndexed(menuRaw, i, Math.max(visible, 1), 0.42F));
                  float rowY = popupY + 51.0F + i * 25.0F + (1.0F - rowReveal) * 7.0F;
                  float rowAlpha = menuOpen * rowReveal;
                  ClickGuiScreen.Rect load = new ClickGuiScreen.Rect(popupX + 7.0F, rowY, popupW - 37.0F, 22.0F);
                  ClickGuiScreen.Rect delete = new ClickGuiScreen.Rect(popupX + popupW - 26.0F, rowY, 19.0F, 22.0F);
                  boolean activeConfig = config.name().equalsIgnoreCase(active);
                  boolean loadHover = load.contains(mouseX, mouseY);
                  float loadPress = this.impulseValue("press:CONFIG_LOAD:" + config.name());
                  ClickGuiScreen.Rect pressedLoad = deflated(load, loadPress * 1.2F);
                  renderer.rounded(
                     pressedLoad.x(),
                     pressedLoad.y(),
                     pressedLoad.w(),
                     pressedLoad.h(),
                     5.0F,
                     this.alpha(
                        ColorUtil.multiplyAlpha(
                           activeConfig ? Theme.ACCENT_SOFT_STRONG : ColorUtil.lerp(Theme.SIDEBAR, Theme.FIELD, loadHover ? 1.0F : 0.0F), rowAlpha
                        )
                     )
                  );
                  this.text(
                     renderer,
                     this.configNameFont(config.name()),
                     this.clip(config.name(), 9.0F, load.w() - 10.0F),
                     load.x() + 7.0F,
                     load.y() + 11.0F + loadPress * 0.5F,
                     9.0F,
                     this.alpha(ColorUtil.multiplyAlpha(activeConfig ? Theme.ACCENT : Theme.TEXT_SECONDARY, rowAlpha))
                  );
                  if (this.configDropdownOpen) {
                     this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_LOAD, load, config.name(), null));
                  }

                  boolean deleteHover = delete.contains(mouseX, mouseY);
                  float delPress = this.impulseValue("press:CONFIG_DEL:" + config.name());
                  ClickGuiScreen.Rect pressedDelete = deflated(delete, delPress * 1.2F);
                  renderer.rounded(
                     pressedDelete.x(),
                     pressedDelete.y(),
                     pressedDelete.w(),
                     pressedDelete.h(),
                     5.0F,
                     this.alpha(
                        ColorUtil.multiplyAlpha(
                           ColorUtil.lerp(Theme.FIELD, ColorUtil.rgba(255, 100, 100, 30), Math.max(deleteHover ? 1.0F : 0.0F, delPress)), rowAlpha
                        )
                     )
                  );
                  this.drawTrashBin(
                     renderer,
                     pressedDelete.x() + 5.0F,
                     pressedDelete.y() + 11.0F,
                     this.alpha(
                        ColorUtil.multiplyAlpha(
                           ColorUtil.lerp(Theme.TEXT_MUTED, ColorUtil.rgba(255, 100, 100, 255), Math.max(deleteHover ? 1.0F : 0.0F, delPress)), rowAlpha
                        )
                     )
                  );
                  if (this.configDropdownOpen) {
                     this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_DEL, delete, config.name(), null));
                  }
               }

               renderer.popScissor();
            }
         }
      }
   }

   private void drawConfigGlyph(Renderer2D renderer, float cx, float cy, int color) {
      float s = 9.0F;
      float x = cx - s * 0.5F;
      float y = cy - s * 0.5F;
      renderer.roundedOutline(x, y, s, s, 2.0F, 1.1F, color);
      renderer.rounded(x + 2.4F, y + 1.4F, 4.4F, 2.8F, 0.8F, color);
      renderer.rounded(x + 2.4F, y + 5.6F, 3.2F, 2.2F, 0.7F, color);
   }

   private void drawConfigCreateDialog(Renderer2D renderer, int mouseX, int mouseY) {
      float rawProgress = this.anim("config_create_dialog").update(this.addingConfig ? 1.0F : 0.0F, 15.0F);
      if (!(rawProgress < 0.01F)) {
         float progress = Math.min(1.0F, Easing.outBack(rawProgress));
         float fade = Math.min(1.0F, progress * 1.35F);
         float scale = 0.9F + progress * 0.1F;
         renderer.superellipse(this.winX, this.winY, this.winW, this.winH, 26.0F, this.alpha(ColorUtil.rgba(0, 0, 0, 140), fade));
         float dialogW = 220.0F * scale;
         float dialogH = 110.0F * scale;
         float dialogX = this.winX + (this.winW - dialogW) * 0.5F;
         float dialogY = this.winY + (this.winH - dialogH) * 0.5F + (1.0F - progress) * -10.0F;
         renderer.overlayBlurRect(dialogX, dialogY, dialogW, dialogH, 12.0F, 9.0F, this.alpha(ColorUtil.rgba(7, 9, 12, 118), fade));
         renderer.superellipse(dialogX, dialogY, dialogW, dialogH, 12.0F, this.alpha(Theme.WINDOW_BORDER, fade));
         renderer.superellipse(dialogX + 1.0F, dialogY + 1.0F, dialogW - 2.0F, dialogH - 2.0F, 11.0F, this.alpha(ColorUtil.rgba(7, 7, 7, 108), fade));
         this.text(
            renderer, Fonts.MEDIUM, "Create config", dialogX + 16.0F * scale, dialogY + 18.0F * scale, 12.0F * scale, this.alpha(Theme.TEXT_PRIMARY, fade)
         );
         float inputX = dialogX + 16.0F * scale;
         float inputY = dialogY + 34.0F * scale;
         float inputW = dialogW - 32.0F * scale;
         float inputH = 24.0F * scale;
         renderer.rounded(inputX, inputY, inputW, inputH, 6.0F * scale, this.alpha(Theme.FIELD, fade));
         String value = this.newConfigName.isEmpty() ? "Name..." : this.newConfigName;
         FontRenderer nameFont = this.configNameFont(value);
         this.text(
            renderer,
            nameFont,
            value,
            inputX + 8.0F * scale,
            inputY + inputH * 0.5F,
            10.0F * scale,
            this.alpha(this.newConfigName.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY, fade)
         );
         if (!this.newConfigName.isEmpty()) {
            float caretAlpha = 120.0F + 110.0F * (float)Math.sin(System.currentTimeMillis() * 0.006);
            float caretX = inputX + 8.0F * scale + nameFont.width(this.newConfigName, 10.0F * scale) + 1.5F;
            renderer.rect(caretX, inputY + 6.0F * scale, 1.2F, inputH - 12.0F * scale, this.alpha(Theme.ACCENT, fade * caretAlpha / 255.0F));
         }

         float buttonY = dialogY + 72.0F * scale;
         ClickGuiScreen.Rect create = new ClickGuiScreen.Rect(dialogX + 16.0F * scale, buttonY, 86.0F * scale, 22.0F * scale);
         this.drawManagerButton(renderer, create, "Create", "press:CONFIG_ADD", mouseX, mouseY, true, fade);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_ADD, create, null, null));
         ClickGuiScreen.Rect cancel = new ClickGuiScreen.Rect(dialogX + dialogW - 102.0F * scale, buttonY, 86.0F * scale, 22.0F * scale);
         this.drawManagerButton(renderer, cancel, "Cancel", "press:cancelcfg", mouseX, mouseY, false, fade);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, cancel, "cancel_add_config", null));
      }
   }

   private void drawTopBar(Renderer2D renderer, int mouseX, int mouseY, float appear) {
      ClickGuiScreen.Rect searchBtn = new ClickGuiScreen.Rect(this.winX + this.winW - 38.0F, this.winY + 12.0F, 26.0F, 26.0F);
      boolean searchHover = searchBtn.contains(mouseX, mouseY);
      float searchAnim = this.anim("search_btn").spring(!searchHover && !this.quickSearchModal.isActive() ? 0.0F : 1.0F, 320.0F, 26.0F);
      float searchPress = this.impulseValue("press:searchbtn");
      if (searchAnim > 0.01F || searchPress > 0.01F) {
         ClickGuiScreen.Rect pressedBtn = deflated(searchBtn, Math.max(searchPress * 1.6F, 0.0F));
         renderer.superellipse(
            pressedBtn.x(),
            pressedBtn.y(),
            pressedBtn.w(),
            pressedBtn.h(),
            13.0F,
            this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(12.0F * Math.max(searchAnim, searchPress))))
         );
      }

      this.drawSearchGlyph(
         renderer,
         searchBtn.x() + searchBtn.w() * 0.5F - Easing.clamp01(searchAnim) * 0.8F - searchPress * 1.2F,
         searchBtn.y() + searchBtn.h() * 0.5F + searchPress * 1.2F,
         this.alpha(ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, Math.max(Easing.clamp01(searchAnim), searchPress)))
      );
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.SEARCH, searchBtn, null, null));
      if (this.selected == Category.SETTINGS) {
         ClickGuiScreen.Rect performance = new ClickGuiScreen.Rect(this.winX + this.winW - 92.0F - 46.0F, this.winY + 11.0F, 92.0F, 27.0F);
         boolean hover = performance.contains(mouseX, mouseY);
         float perfHover = this.anim("perf_chip").update(!hover && !this.performanceMenuOpen ? 0.0F : 1.0F, 14.0F);
         float perfPress = this.impulseValue("press:perfchip");
         ClickGuiScreen.Rect pressed = deflated(performance, perfPress * 1.4F);
         renderer.rounded(
            pressed.x(),
            pressed.y(),
            pressed.w(),
            pressed.h(),
            8.0F,
            this.alpha(ColorUtil.lerp(Theme.CHIP, Theme.ACCENT_SOFT_STRONG, Math.max(perfHover, perfPress * 0.8F)))
         );
         String value = ClientSettings.fpsBoost() ? "FPS Boost" : "Quality";
         this.text(
            renderer,
            Fonts.MEDIUM,
            value,
            pressed.x() + 12.0F,
            pressed.y() + 13.5F + perfPress * 0.6F,
            9.5F,
            this.alpha(ColorUtil.lerp(Theme.TEXT_PRIMARY, Theme.ACCENT, Math.max(perfHover, perfPress * 0.8F)))
         );
         float caretPerfFlip = this.anim("caret_perf").spring(this.performanceMenuOpen ? 1.0F : 0.0F, 320.0F, 26.0F);
         this.drawTinyCaret(
            renderer, pressed.x() + pressed.w() - 13.0F, pressed.y() + 13.0F + perfPress * 0.6F, Theme.TEXT_MUTED, Easing.clamp01(caretPerfFlip)
         );
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.APP_PERFORMANCE, performance, "menu", null));
      }
   }

   private void drawSearchGlyph(Renderer2D renderer, float cx, float cy, int color) {
      renderer.circleOutline(cx - 1.4F, cy - 1.4F, 4.9F, 1.5F, color);
      renderer.rounded(cx + 1.9F, cy + 1.9F, 2.1F, 2.1F, 1.0F, color);
      renderer.rounded(cx + 3.1F, cy + 3.1F, 2.1F, 2.1F, 1.0F, color);
   }

   private String getCategoryEnglishName(Category category) {
      return switch (category) {
         case COMBAT -> "Combat";
         case MOVEMENT -> "Movement";
         case VISUALS -> "Visuals";
         case PLAYER -> "Player";
         case PVE -> "PvE";
         case SWORDS -> "Swords";
         case COSMETICS -> "Cosmetics";
         case MISCELLANEOUS -> "Misc";
         case EVENTS -> "Events";
         case SETTINGS -> "Interface";
      };
   }

   private String getCategoryDescription(Category category) {
      return switch (category) {
         case COMBAT -> this.label("Combat and targeting modules.", "Боевые и целевые модули.");
         case MOVEMENT -> this.label("Movement and mobility modules.", "Модули движения и мобильности.");
         case VISUALS -> this.label("World, interface, and player visuals.", "Визуал мира, интерфейса и игрока.");
         case PLAYER -> this.label("Player and inventory utilities.", "Утилиты игрока и инвентаря.");
         case PVE -> this.label("Farming and automated PvE routines.", "Фарм и автоматизация PvE.");
         case SWORDS -> this.label("Custom 3D sword replacement models.", "Кастомные 3D модели мечей.");
         case COSMETICS -> this.label("Cosmetic catalog and player preview.", "Каталог косметики и предпросмотр персонажа.");
         case MISCELLANEOUS -> this.label("Additional client utilities.", "Дополнительные утилиты клиента.");
         case EVENTS -> this.label("Active HolyWorld events and servers tracker.", "Отслеживание активных ивентов HolyWorld.");
         case SETTINGS -> this.label("Personalize the client interface and performance.", "Настройка интерфейса и производительности.");
      };
   }

   private String label(String english, String russian) {
      return ClientSettings.language() == ClientSettings.Language.RUSSIAN ? russian : english;
   }

   private Identifier skinForUsername(String username) {
      Minecraft mc = Minecraft.getInstance();

      try {
         if (mc.getConnection() != null) {
            for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
               if (info != null && info.getProfile() != null && info.getProfile().name() != null && info.getProfile().name().equalsIgnoreCase(username)) {
                  PlayerSkin skin = info.getSkin();
                  if (skin != null && skin.body() != null) {
                     return skin.body().texturePath() != null ? skin.body().texturePath() : skin.body().id();
                  }
               }
            }
         }
      } catch (Throwable var6) {
      }

      UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
      return DefaultPlayerSkin.get(offlineId).body().id();
   }

   private void drawSettingsPage(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float pageAlpha) {
      float pad = 14.0F;
      float gap = 12.0F;
      if (!this.showAccounts && !this.showConfigs) {
         float cardW = (w - pad * 2.0F - gap) * 0.5F;
         float left = x + pad;
         float right = left + cardW + gap;
         float leftReveal = Easing.outCubic(Motion.revealIndexed(pageAlpha, 0, 3, 0.5F));
         float rightReveal = Easing.outCubic(Motion.revealIndexed(pageAlpha, 1, 3, 0.5F));
         float effectsReveal = Easing.outCubic(Motion.revealIndexed(pageAlpha, 2, 3, 0.5F));
         float topH = 192.0F;
         float top = y + 14.0F + (1.0F - Math.min(leftReveal, rightReveal)) * 10.0F;
         float bottomY = top + topH + gap + (1.0F - effectsReveal) * 6.0F;
         float effectsH = 80.0F;
         FontRenderer labelFont = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? Fonts.REGULAR : Fonts.MEDIUM;
         this.drawSettingsCard(renderer, left, top, cardW, topH, pageAlpha * leftReveal);
         this.drawSettingsCard(renderer, right, top, cardW, topH, pageAlpha * rightReveal);
         this.drawSettingsCard(renderer, left, bottomY, cardW, effectsH, pageAlpha * effectsReveal);
         float savedPageAlpha = this.frameAlpha;
         this.frameAlpha = pageAlpha * leftReveal;
         this.text(renderer, labelFont, this.label("APPEARANCE", "ВНЕШНИЙ ВИД"), left + 12.0F, top + 16.0F, 8.0F, this.alpha(Theme.TEXT_MUTED));
         this.text(renderer, labelFont, this.label("Accent color", "Цвет акцента"), left + 12.0F, top + 35.0F, 10.0F, this.alpha(Theme.TEXT_PRIMARY));
         int[] colors = new int[]{-10777345, -7643914, -2860054, -38006, -27296, -14249, -11220596, -13125143};
         float swatchX = left + 12.0F;
         float swatchStep = 23.5F;

         for (int i = 0; i <= colors.length; i++) {
            int swatchColor = i == 0 ? this.customAccentColor.get() : colors[i - 1];
            ClickGuiScreen.Rect swatch = new ClickGuiScreen.Rect(swatchX + i * 23.5F, top + 47.0F, 18.0F, 18.0F);
            boolean active = (ClientSettings.clientColor() & 16777215) == (swatchColor & 16777215);
            String swatchKey = "app_color:" + i;
            Animation activeFlag = this.anim("appcol_active:" + i);
            boolean wasActive = activeFlag.value() > 0.5F;
            if (pageAlpha > 0.9F && active && !wasActive) {
               this.impulse("pick:" + swatchKey);
            }

            activeFlag.set(active ? 1.0F : 0.0F);
            float hover = this.anim(swatchKey).spring(swatch.contains(mouseX, mouseY) && !active ? 1.0F : 0.0F, 320.0F, 26.0F);
            float pick = this.impulseValue("pick:" + swatchKey);
            float pickBounce = (float)Math.sin(pick * Math.PI) * 2.2F;
            float grow = active ? 1.65F : Easing.clamp01(hover) * 0.9F;
            renderer.shadow(
               swatch.x() - 1.0F, swatch.y() - 1.0F, swatch.w() + 2.0F, swatch.h() + 2.0F, 5.5F, 4.0F, this.alpha(ColorUtil.rgba(0, 0, 0, active ? 92 : 48))
            );
            renderer.rounded(
               swatch.x() - grow,
               swatch.y() - grow,
               swatch.w() + grow * 2.0F,
               swatch.h() + grow * 2.0F,
               5.5F,
               this.alpha(active ? Theme.TEXT_PRIMARY : ColorUtil.rgba(255, 255, 255, 18))
            );
            float bounce = pickBounce;
            renderer.rounded(
               swatch.x() - bounce * 0.5F,
               swatch.y() - bounce * 0.5F,
               swatch.w() + bounce,
               swatch.h() + bounce,
               4.2F,
               this.alpha(active ? ColorUtil.lerp(swatchColor, -1, pick * 0.55F) : swatchColor)
            );
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.APP_COLOR, swatch, i == 0 ? this.customAccentColor : swatchColor, null));
         }

         this.text(renderer, labelFont, this.label("Language", "Язык"), left + 12.0F, top + 91.0F, 10.0F, this.alpha(Theme.TEXT_PRIMARY));
         String languageValue = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? "Русский" : "English";
         ClickGuiScreen.Rect languageButton = new ClickGuiScreen.Rect(left + 12.0F, top + 102.0F, cardW - 24.0F, 25.0F);
         this.drawSelectButton(renderer, languageButton, languageValue, languageButton.contains(mouseX, mouseY), this.languageMenuOpen);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.APP_LANGUAGE, languageButton, "menu", null));
         this.text(renderer, labelFont, this.label("Developer mode", "Режим разработчика"), left + 12.0F, top + 135.0F, 10.0F, this.alpha(Theme.TEXT_PRIMARY));
         ClickGuiScreen.Rect devButton = new ClickGuiScreen.Rect(left + 12.0F, top + 146.0F, cardW - 24.0F, 25.0F);
         this.drawSelectButton(renderer, devButton, ClientSettings.developerMode() ? "Вкл" : "Выкл", devButton.contains(mouseX, mouseY), false);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.APP_DEV, devButton, "toggle", null));
         this.frameAlpha = pageAlpha * rightReveal;
         this.text(renderer, labelFont, this.label("INTERFACE", "ИНТЕРФЕЙС"), right + 12.0F, top + 16.0F, 8.0F, this.alpha(Theme.TEXT_MUTED));
         this.drawAppSetting(
            renderer,
            right + 12.0F,
            top + 34.0F,
            cardW - 24.0F,
            this.label("UI scale", "Масштаб интерфейса"),
            ClientSettings.uiScale(),
            0.5F,
            0.9F,
            ClickGuiScreen.SlotType.APP_SCALE,
            String.format(Locale.US, "%.0f%%", ClientSettings.uiScale() * 100.0F),
            mouseX,
            mouseY
         );
         this.drawAppSetting(
            renderer,
            right + 12.0F,
            top + 87.0F,
            cardW - 24.0F,
            this.label("Glass opacity", "Плотность стекла"),
            ClientSettings.glassDensity(),
            0.08F,
            1.0F,
            ClickGuiScreen.SlotType.APP_DENSITY,
            Math.round(ClientSettings.glassDensity() * 100.0F) + "%",
            mouseX,
            mouseY
         );
         this.frameAlpha = pageAlpha * effectsReveal;
         this.text(renderer, labelFont, this.label("EFFECTS", "ЭФФЕКТЫ"), left + 12.0F, bottomY + 16.0F, 8.0F, this.alpha(Theme.TEXT_MUTED));
         this.drawAppSetting(
            renderer,
            left + 12.0F,
            bottomY + 34.0F,
            cardW - 24.0F,
            this.label("Background blur", "Сила размытия"),
            ClientSettings.blurStrength(),
            1.0F,
            24.0F,
            ClickGuiScreen.SlotType.APP_BLUR,
            Integer.toString(Math.round(ClientSettings.blurStrength())),
            mouseX,
            mouseY
         );
         this.frameAlpha = savedPageAlpha;
      } else {
         if (this.showAccounts) {
            this.drawAccountsManager(renderer, x, y, w, h, mouseX, mouseY, pageAlpha);
         } else {
            this.drawConfigsManager(renderer, x, y, w, h, mouseX, mouseY, pageAlpha);
         }
      }
   }

   private void drawEventsPage(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float pageAlpha) {
      float pad = 12.0F;
      float gap = 10.0F;
      float headerH = 28.0F;
      float titleY = y + pad + 8.0F - this.scroll;
      HolyEventsTracker.ServerType serverType = HolyEventsTracker.INSTANCE.currentServer();
      String serverTitle = serverType == HolyEventsTracker.ServerType.HOLYWORLD
         ? this.label("HolyWorld Events", "Ивенты HolyWorld")
         : this.label("FunTime Events", "Ивенты FunTime");
      this.text(renderer, Fonts.MEDIUM, serverTitle, x + pad, titleY, 13.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.SECTION, pageAlpha)));
      String switchLabel = serverType == HolyEventsTracker.ServerType.HOLYWORLD ? "FT" : "HW";
      ClickGuiScreen.Rect switchBtn = new ClickGuiScreen.Rect(x + w - pad - 28.0F, y + pad - this.scroll, 28.0F, 20.0F);
      boolean switchHover = switchBtn.contains(mouseX, mouseY);
      float switchPress = this.impulseValue("press:eventswitch");
      ClickGuiScreen.Rect pressedSwitch = deflated(switchBtn, switchPress * 1.4F);
      renderer.rounded(
         pressedSwitch.x(),
         pressedSwitch.y(),
         pressedSwitch.w(),
         pressedSwitch.h(),
         5.0F,
         this.alpha(
            ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.FIELD, Theme.ACCENT_SOFT_STRONG, Math.max(switchHover ? 1.0F : 0.0F, switchPress * 0.8F)), pageAlpha)
         )
      );
      this.centeredText(
         renderer,
         Fonts.MEDIUM,
         switchLabel,
         pressedSwitch,
         9.5F,
         this.alpha(ColorUtil.multiplyAlpha(ColorUtil.lerp(switchHover ? Theme.ACCENT : Theme.TEXT_PRIMARY, Theme.ACCENT, switchPress), pageAlpha))
      );
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.EVENT_REFRESH, switchBtn, null, null));
      float startY = y + pad + headerH - this.scroll;
      int columns = w >= 420.0F ? 2 : 1;
      float colW = (w - pad * 2.0F - gap * (columns - 1)) / columns;
      List<HolyEventsTracker.EventEntry> events = HolyEventsTracker.INSTANCE.getEvents();
      int totalEvents = events.size();
      int totalRows = (totalEvents + columns - 1) / columns;
      float curRowY = startY;

      for (int row = 0; row < totalRows; row++) {
         float maxRowCardH = 64.0F;

         for (int c = 0; c < columns; c++) {
            int idx = row * columns + c;
            if (idx < totalEvents) {
               HolyEventsTracker.EventEntry ev = events.get(idx);
               int chipRows = 1;
               if (!ev.servers().isEmpty()) {
                  float rowWidth = 0.0F;
                  float contentPad = 10.0F;
                  float maxRowW = colW - contentPad * 2.0F;

                  for (int srv : ev.servers()) {
                     String srvStr = String.valueOf(srv);
                     float curChipW = Math.max(24.0F, Fonts.MEDIUM.width(srvStr, 9.0F) + 12.0F);
                     if (rowWidth > 0.0F && rowWidth + curChipW > maxRowW) {
                        chipRows++;
                        rowWidth = curChipW + 5.0F;
                     } else {
                        rowWidth += curChipW + 5.0F;
                     }
                  }
               }

               float cardH = ev.servers().isEmpty() ? 64.0F : 44.0F + chipRows * 23.0F;
               if (cardH > maxRowCardH) {
                  maxRowCardH = cardH;
               }
            }
         }

         float rowAppear = (float)Math.min(1.0, Math.max(0.0, (pageAlpha - row * 0.04) / 0.7));
         rowAppear = Easing.outBack(rowAppear) * pageAlpha;
         float rowOffset = (1.0F - rowAppear) * 16.0F;
         float actualRowY = curRowY + rowOffset;

         for (int c = 0; c < columns; c++) {
            int idx = row * columns + c;
            if (idx >= totalEvents) {
               break;
            }

            HolyEventsTracker.EventEntry event = events.get(idx);
            float cardX = x + pad + c * (colW + gap);
            float cardH = maxRowCardH;
            float radius = Math.min(10.0F, Math.min(colW, cardH) * 0.5F);
            int bgTint = ColorUtil.rgba(16, 20, 16, 195);
            renderer.superellipse(cardX, actualRowY, colW, cardH, radius, this.alpha(ColorUtil.multiplyAlpha(bgTint, rowAppear)));
            float contentPad = 10.0F;
            String name = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? event.displayName() : event.id();
            this.text(
               renderer, Fonts.MEDIUM, name, cardX + contentPad, actualRowY + 14.0F, 10.5F, this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, rowAppear))
            );
            this.text(
               renderer,
               Fonts.REGULAR,
               event.description(),
               cardX + contentPad,
               actualRowY + 26.0F,
               7.5F,
               this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, rowAppear))
            );
            List<Integer> servers = event.servers();
            if (!servers.isEmpty()) {
               String countStr = servers.size() + (ClientSettings.language() == ClientSettings.Language.RUSSIAN ? " серв." : " srv");
               float countW = Fonts.REGULAR.width(countStr, 7.5F) + 10.0F;
               float countX = cardX + colW - contentPad - countW;
               renderer.rounded(countX, actualRowY + 7.0F, countW, 14.0F, 4.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, rowAppear)));
               this.centeredText(
                  renderer,
                  Fonts.REGULAR,
                  countStr,
                  new ClickGuiScreen.Rect(countX, actualRowY + 7.0F, countW, 14.0F),
                  7.5F,
                  this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, rowAppear))
               );
            }

            if (servers.isEmpty()) {
               this.text(
                  renderer,
                  Fonts.REGULAR,
                  this.label("No active servers", "Нет активных серверов"),
                  cardX + contentPad,
                  actualRowY + 44.0F,
                  8.0F,
                  this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, rowAppear))
               );
            } else {
               float curX = cardX + contentPad;
               float curY = actualRowY + 36.0F;
               float maxRowW = colW - contentPad * 2.0F;

               for (int srv : servers) {
                  String srvStr = String.valueOf(srv);
                  float curChipW = Math.max(24.0F, Fonts.MEDIUM.width(srvStr, 9.0F) + 12.0F);
                  if (curX + curChipW > cardX + contentPad + maxRowW) {
                     curX = cardX + contentPad;
                     curY += 23.0F;
                  }

                  ClickGuiScreen.Rect chipRect = new ClickGuiScreen.Rect(curX, curY, curChipW, 18.0F);
                  boolean chipHover = chipRect.contains(mouseX, mouseY);
                  float chipHoverAnim = Easing.clamp01(this.anim("evchip:" + event.id() + ":" + srv).spring(chipHover ? 1.0F : 0.0F, 320.0F, 26.0F));
                  float chipPress = this.impulseValue("press:EVENT_SERVER_RCT:" + srv + ":" + event.id());
                  ClickGuiScreen.Rect pressedChip = deflated(chipRect, chipPress * 1.2F);
                  int fill = ColorUtil.lerp(Theme.FIELD, Theme.ACCENT_SOFT_STRONG, Math.max(chipHoverAnim, chipPress));
                  int txtColor = ColorUtil.lerp(Theme.TEXT_PRIMARY, Theme.ACCENT, Math.max(chipHoverAnim, chipPress));
                  renderer.rounded(
                     pressedChip.x(), pressedChip.y(), pressedChip.w(), pressedChip.h(), 5.0F, this.alpha(ColorUtil.multiplyAlpha(fill, rowAppear))
                  );
                  this.centeredText(renderer, Fonts.MEDIUM, srvStr, pressedChip, 9.0F, this.alpha(ColorUtil.multiplyAlpha(txtColor, rowAppear)));
                  this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.EVENT_SERVER_RCT, chipRect, srv, null));
                  curX += curChipW + 5.0F;
               }
            }
         }

         curRowY += maxRowCardH + gap;
      }

      this.contentHeight = curRowY + this.scroll - (y + pad);
   }

   private void drawSwordsPage(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float pageAlpha) {
      float pad = 12.0F;
      float gap = 8.0F;
      float headerH = 26.0F;
      float titleY = y + pad + 8.0F - this.scroll;
      this.text(renderer, Fonts.MEDIUM, this.label("Models", "Модели"), x + pad, titleY, 13.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.SECTION, pageAlpha)));
      float titleWidth = Fonts.MEDIUM.width(this.label("Models", "Модели"), 13.0F);
      String countStr = SwordsData.ALL.size() + " " + this.label("swords", "мечей");
      this.text(
         renderer, Fonts.REGULAR, countStr, x + pad + titleWidth + 10.0F, titleY + 0.5F, 9.5F, this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, pageAlpha))
      );
      float startY = y + pad + headerH - this.scroll;
      List<SwordsData.SwordEntry> entries = new ArrayList<>();
      boolean includeNone = true;
      if (!this.search.isBlank()) {
         String query = this.search.toLowerCase(Locale.ROOT);
         includeNone = "none".contains(query) || "нет".contains(query) || "по умолчанию".contains(query);

         for (SwordsData.SwordEntry entry : SwordsData.ALL) {
            if (entry.name().toLowerCase(Locale.ROOT).contains(query)) {
               entries.add(entry);
            }
         }
      } else {
         entries.addAll(SwordsData.ALL);
      }

      int totalCount = (includeNone ? 1 : 0) + entries.size();
      int columns = w >= 520.0F ? 5 : (w >= 400.0F ? 4 : 3);
      float colW = (w - pad * 2.0F - gap * (columns - 1)) / columns;
      float cardH = colW * 0.96F;
      String currentModel = ItemReplacer.INSTANCE != null && ItemReplacer.INSTANCE.isEnabled() ? ItemReplacer.INSTANCE.model.get() : "None";
      long now = System.currentTimeMillis();
      int itemIndex = 0;
      if (includeNone) {
         int row = itemIndex / columns;
         int col = itemIndex % columns;
         float cardX = x + pad + col * (colW + gap);
         float cardY = startY + row * (cardH + gap);
         float cardAppear = (float)Math.min(1.0, Math.max(0.0, (pageAlpha - Math.min(15, row) * 0.03) / 0.7));
         cardAppear = Easing.outBack(cardAppear) * pageAlpha;
         float cardOffset = (1.0F - cardAppear) * 12.0F;
         float actualCardY = cardY + cardOffset;
         ClickGuiScreen.Rect cardRect = new ClickGuiScreen.Rect(cardX, actualCardY, colW, cardH);
         boolean hovered = cardRect.contains(mouseX, mouseY);
         boolean selected = "None".equalsIgnoreCase(currentModel) || ItemReplacer.INSTANCE != null && !ItemReplacer.INSTANCE.isEnabled();
         float cardPress = this.impulseValue("press:SWORD_SELECT:none");
         float hoverAnim = this.anim("sword_hov:none").spring(hovered ? 1.0F : 0.0F, 320.0F, 26.0F);
         float selectAnim = this.anim("sword_sel:none").update(selected ? 1.0F : 0.0F, 12.0F);
         float radius = Math.min(10.0F, Math.min(colW, cardH) * 0.5F);
         int bgTint = ColorUtil.rgba(16, 20, 16, 195);
         float cardScale = 1.0F - cardPress * 0.045F;
         ClickGuiScreen.Rect drawnRect = new ClickGuiScreen.Rect(
            cardX + colW * (1.0F - cardScale) * 0.5F, actualCardY + cardH * (1.0F - cardScale) * 0.5F, colW * cardScale, cardH * cardScale
         );
         renderer.superellipse(drawnRect.x(), drawnRect.y(), drawnRect.w(), drawnRect.h(), radius, this.alpha(ColorUtil.multiplyAlpha(bgTint, cardAppear)));
         if (hoverAnim > 0.01F) {
            renderer.superellipse(
               drawnRect.x(),
               drawnRect.y(),
               drawnRect.w(),
               drawnRect.h(),
               radius,
               this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(14.0F * Easing.clamp01(hoverAnim) * cardAppear)))
            );
         }

         if (selectAnim > 0.01F) {
            renderer.superellipse(
               drawnRect.x(),
               drawnRect.y(),
               drawnRect.w(),
               drawnRect.h(),
               radius,
               this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, selectAnim * cardAppear))
            );
            renderer.superellipse(
               drawnRect.x(),
               drawnRect.y(),
               drawnRect.w(),
               drawnRect.h(),
               radius,
               this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 0.4F * selectAnim * cardAppear))
            );
         }

         if (cardPress > 0.02F) {
            renderer.superellipseOutline(
               drawnRect.x(), drawnRect.y(), drawnRect.w(), drawnRect.h(), radius, 1.3F, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 150.0F * cardPress))
            );
         }

         int textColor = this.alpha(
            ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, Easing.clamp01(hoverAnim)), Theme.ACCENT, selectAnim)
         );
         this.centeredText(renderer, Fonts.MEDIUM, "None", drawnRect, 11.5F * cardScale, textColor);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.SWORD_SELECT, cardRect, "None", null));
         itemIndex++;
      }

      for (SwordsData.SwordEntry entry : entries) {
         int row = itemIndex / columns;
         int col = itemIndex % columns;
         float cardX = x + pad + col * (colW + gap);
         float cardY = startY + row * (cardH + gap);
         float cardAppear = (float)Math.min(1.0, Math.max(0.0, (pageAlpha - Math.min(15, row) * 0.03) / 0.7));
         cardAppear = Easing.outBack(cardAppear) * pageAlpha;
         float cardOffset = (1.0F - cardAppear) * 12.0F;
         float actualCardY = cardY + cardOffset;
         ClickGuiScreen.Rect cardRect = new ClickGuiScreen.Rect(cardX, actualCardY, colW, cardH);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.SWORD_SELECT, cardRect, entry.name(), null));
         itemIndex++;
         if (!(actualCardY + cardH < y - 10.0F) && !(actualCardY > y + h + 10.0F)) {
            boolean hovered = cardRect.contains(mouseX, mouseY);
            boolean selected = entry.name().equalsIgnoreCase(currentModel);
            float cardPress = this.impulseValue("press:SWORD_SELECT:" + entry.name());
            float hoverAnim = this.anim("sword_hov:" + entry.name()).spring(hovered ? 1.0F : 0.0F, 320.0F, 26.0F);
            float selectAnim = this.anim("sword_sel:" + entry.name()).update(selected ? 1.0F : 0.0F, 12.0F);
            float radius = Math.min(10.0F, Math.min(colW, cardH) * 0.5F);
            int bgTint = ColorUtil.rgba(16, 20, 16, 195);
            float cardScale = 1.0F - cardPress * 0.045F;
            ClickGuiScreen.Rect drawnRect = new ClickGuiScreen.Rect(
               cardX + colW * (1.0F - cardScale) * 0.5F, actualCardY + cardH * (1.0F - cardScale) * 0.5F, colW * cardScale, cardH * cardScale
            );
            renderer.superellipse(drawnRect.x(), drawnRect.y(), drawnRect.w(), drawnRect.h(), radius, this.alpha(ColorUtil.multiplyAlpha(bgTint, cardAppear)));
            if (Easing.clamp01(hoverAnim) > 0.01F) {
               renderer.superellipse(
                  drawnRect.x(),
                  drawnRect.y(),
                  drawnRect.w(),
                  drawnRect.h(),
                  radius,
                  this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(14.0F * Easing.clamp01(hoverAnim) * cardAppear)))
               );
            }

            if (selectAnim > 0.01F) {
               renderer.superellipse(
                  drawnRect.x(),
                  drawnRect.y(),
                  drawnRect.w(),
                  drawnRect.h(),
                  radius,
                  this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, selectAnim * cardAppear))
               );
               renderer.superellipse(
                  drawnRect.x(),
                  drawnRect.y(),
                  drawnRect.w(),
                  drawnRect.h(),
                  radius,
                  this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 0.4F * selectAnim * cardAppear))
               );
            }

            if (cardPress > 0.02F) {
               renderer.superellipseOutline(
                  drawnRect.x(),
                  drawnRect.y(),
                  drawnRect.w(),
                  drawnRect.h(),
                  radius,
                  1.3F,
                  this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 150.0F * cardPress))
               );
            }

            float cx = drawnRect.x() + drawnRect.w() * 0.5F;
            float cy = drawnRect.y() + drawnRect.h() * 0.4F;
            float previewSize = colW * 0.54F;
            float size = previewSize * (1.0F + Easing.clamp01(hoverAnim) * 0.12F);
            if (hoverAnim > 0.01F) {
               float bladeSpin = (float)(now % 2200L / 2200.0 * Math.PI * 2.0) * Easing.clamp01(hoverAnim);
               float pitchTilt = 0.22F * (1.0F - Easing.clamp01(hoverAnim)) + (0.22F + (float)Math.sin(now * 0.003) * 0.06F) * Easing.clamp01(hoverAnim);
               Sword3DModelRenderer.render(
                  renderer, entry.name(), entry.texturePath(), cx, cy, size, bladeSpin, pitchTilt, this.alpha(ColorUtil.multiplyAlpha(-1, cardAppear))
               );
            } else {
               renderer.image(entry.previewPath(), cx - size * 0.5F, cy - size * 0.5F, size, size, this.alpha(ColorUtil.multiplyAlpha(-1, cardAppear)));
            }

            int textColor = this.alpha(
               ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, Easing.clamp01(hoverAnim)), Theme.ACCENT, selectAnim)
            );
            this.centeredText(
               renderer,
               Fonts.REGULAR,
               this.clip(entry.name(), 8.5F, colW - 8.0F),
               new ClickGuiScreen.Rect(drawnRect.x(), drawnRect.y() + drawnRect.h() - 14.0F, drawnRect.w(), 12.0F),
               8.5F,
               textColor
            );
         }
      }

      int totalRows = (totalCount + columns - 1) / columns;
      this.contentHeight = headerH + totalRows * (cardH + gap) + pad * 2.0F;
   }

   private void drawCosmeticsPage(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float pageAlpha) {
      float pad = 12.0F;
      float gap = 8.0F;
      float titleY = y + pad + 6.0F - this.scroll;
      this.text(renderer, Fonts.MEDIUM, this.label("Cosmetics", "Косметика"), x + pad, titleY, 13.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.SECTION, pageAlpha)));
      float titleWidth = Fonts.MEDIUM.width(this.label("Cosmetics", "Косметика"), 13.0F);
      String countStr = CosmeticCatalog.INSTANCE.all().size() + " " + this.label("items", "предметов");
      this.text(
         renderer, Fonts.REGULAR, countStr, x + pad + titleWidth + 10.0F, titleY + 0.5F, 9.5F, this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, pageAlpha))
      );

      CosmeticCategory[] tabs = new CosmeticCategory[]{null, CosmeticCategory.WINGS, CosmeticCategory.HATS, CosmeticCategory.BACK, CosmeticCategory.PETS, CosmeticCategory.CAPES};
      float chipY = y + pad + 28.0F - this.scroll;
      float chipX = x + pad;
      for (int i = 0; i < tabs.length; i++) {
         String tabLabel = tabs[i] == null
            ? this.label("All", "Все")
            : (ClientSettings.language() == ClientSettings.Language.RUSSIAN ? tabs[i].displayName() : tabs[i].englishName());
         float chipW = Fonts.MEDIUM.width(tabLabel, 9.0F) + 18.0F;
         ClickGuiScreen.Rect chip = new ClickGuiScreen.Rect(chipX, chipY, chipW, 20.0F);
         boolean active = this.cosmeticTab == tabs[i];
         boolean hovered = chip.contains(mouseX, mouseY);
         float hover = this.anim("cos_chip:" + i).update(hovered ? 1.0F : 0.0F, 16.0F);
         int fill = active ? Theme.ACCENT_SOFT_STRONG : ColorUtil.lerp(Theme.FIELD, Theme.CHIP, Easing.clamp01(hover));
         renderer.superellipse(chip.x(), chip.y(), chip.w(), chip.h(), 8.0F, this.alpha(ColorUtil.multiplyAlpha(fill, pageAlpha)));
         if (active) {
            renderer.superellipseOutline(chip.x(), chip.y(), chip.w(), chip.h(), 8.0F, 1.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, pageAlpha)));
         }

         this.centeredText(
            renderer,
            Fonts.MEDIUM,
            tabLabel,
            chip,
            9.0F,
            this.alpha(ColorUtil.multiplyAlpha(active ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY, pageAlpha))
         );
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.COSMETIC_TAB, chip, tabs[i], null));
         chipX += chipW + 5.0F;
      }

      float previewW = Math.min(236.0F, w * 0.42F);
      float previewX = x + w - pad - previewW;
      float previewY = y + pad;
      float previewH = h - pad * 2.0F;
      ClickGuiScreen.Rect panel = new ClickGuiScreen.Rect(previewX, previewY, previewW, previewH);
      this.cosmeticPreviewRect = panel;
      renderer.superellipse(
         panel.x(), panel.y(), panel.w(), panel.h(), 12.0F, this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(16, 20, 16, 195), pageAlpha))
      );
      renderer.superellipseOutline(
         panel.x(), panel.y(), panel.w(), panel.h(), 12.0F, 1.0F, this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(255, 255, 255, 22), pageAlpha))
      );
      this.text(
         renderer,
         Fonts.MEDIUM,
         this.label("Preview", "Предпросмотр"),
         panel.x() + 12.0F,
         panel.y() + 14.0F,
         10.0F,
         this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, pageAlpha))
      );
      this.text(
         renderer,
         Fonts.REGULAR,
         this.label("Drag to rotate", "Крутится перетаскиванием"),
         panel.x() + 12.0F,
         panel.y() + 30.0F,
         8.0F,
         this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, pageAlpha))
      );
      if (pageAlpha > 0.35F) {
         this.drawCosmeticPreview(renderer, panel);
      }

      float gridX = x + pad;
      float gridW = Math.max(120.0F, previewX - gap - gridX);
      float gridY = chipY + 32.0F;
      int columns = gridW >= 330.0F ? 3 : 2;
      float colW = (gridW - gap * (columns - 1)) / columns;
      float cardH = colW * 0.92F;

      List<CosmeticEntry> source = this.cosmeticTab == null
         ? CosmeticCatalog.INSTANCE.all()
         : CosmeticCatalog.INSTANCE.byCategory(this.cosmeticTab);
      List<CosmeticEntry> entries = new ArrayList<>();
      if (this.search.isBlank()) {
         entries.addAll(source);
      } else {
         String query = this.search.toLowerCase(Locale.ROOT);
         for (CosmeticEntry entry : source) {
            if (entry.name().toLowerCase(Locale.ROOT).contains(query)) {
               entries.add(entry);
            }
         }
      }

      boolean showNone = this.cosmeticTab != null;
      int totalCount = entries.size() + (showNone ? 1 : 0);
      int itemIndex = 0;
      if (showNone) {
         int row = 0;
         float cardX = gridX;
         float cardY = gridY;
         float cardAppear = this.cosmeticCardAppear(pageAlpha, row);
         ClickGuiScreen.Rect cardRect = new ClickGuiScreen.Rect(cardX, cardY, colW, cardH);
         boolean selected = CosmeticCatalog.INSTANCE.equipped(this.cosmeticTab) == null;
         boolean hovered = cardRect.contains(mouseX, mouseY);
         this.drawCosmeticCard(renderer, cardRect, "none", this.label("Take off", "Снять"), null, selected, hovered, cardAppear);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.COSMETIC_CLEAR, cardRect, this.cosmeticTab, null));
         itemIndex++;
      }

      for (CosmeticEntry entry : entries) {
         int row = itemIndex / columns;
         int col = itemIndex % columns;
         float cardX = gridX + col * (colW + gap);
         float cardY = gridY + row * (cardH + gap);
         itemIndex++;
         if (cardY + cardH < y - 10.0F || cardY > y + h + 10.0F) {
            continue;
         }

         float cardAppear = this.cosmeticCardAppear(pageAlpha, row);
         ClickGuiScreen.Rect cardRect = new ClickGuiScreen.Rect(cardX, cardY, colW, cardH);
         boolean selected = CosmeticCatalog.INSTANCE.isEquipped(entry);
         boolean hovered = cardRect.contains(mouseX, mouseY);
         this.drawCosmeticCard(renderer, cardRect, entry.slug(), entry.name(), entry.previewPath(), selected, hovered, cardAppear);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.COSMETIC_SELECT, cardRect, entry, null));
      }

      int totalRows = (totalCount + columns - 1) / columns;
      this.contentHeight = 28.0F + 32.0F + totalRows * (cardH + gap) + pad * 2.0F;
   }

   private float cosmeticCardAppear(float pageAlpha, int row) {
      float appear = (float)Math.min(1.0, Math.max(0.0, (pageAlpha - Math.min(15, row) * 0.03) / 0.7));
      return Easing.outBack(appear) * pageAlpha;
   }

   private void drawCosmeticCard(
      Renderer2D renderer,
      ClickGuiScreen.Rect card,
      String key,
      String title,
      @Nullable String previewPath,
      boolean selected,
      boolean hovered,
      float cardAppear
   ) {
      float press = this.impulseValue("press:COSMETIC:" + key);
      float hoverAnim = this.anim("cos_hov:" + key).spring(hovered ? 1.0F : 0.0F, 320.0F, 26.0F);
      float selectAnim = this.anim("cos_sel:" + key).update(selected ? 1.0F : 0.0F, 12.0F);
      float radius = Math.min(10.0F, Math.min(card.w(), card.h()) * 0.5F);
      float cardScale = 1.0F - press * 0.045F;
      ClickGuiScreen.Rect drawn = new ClickGuiScreen.Rect(
         card.x() + card.w() * (1.0F - cardScale) * 0.5F,
         card.y() + card.h() * (1.0F - cardScale) * 0.5F,
         card.w() * cardScale,
         card.h() * cardScale
      );
      renderer.superellipse(
         drawn.x(), drawn.y(), drawn.w(), drawn.h(), radius, this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(16, 20, 16, 195), cardAppear))
      );
      if (Easing.clamp01(hoverAnim) > 0.01F) {
         renderer.superellipse(
            drawn.x(),
            drawn.y(),
            drawn.w(),
            drawn.h(),
            radius,
            this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(14.0F * Easing.clamp01(hoverAnim) * cardAppear)))
         );
      }

      if (selectAnim > 0.01F) {
         renderer.superellipse(
            drawn.x(), drawn.y(), drawn.w(), drawn.h(), radius, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT_SOFT_STRONG, selectAnim * cardAppear))
         );
         renderer.superellipse(
            drawn.x(), drawn.y(), drawn.w(), drawn.h(), radius, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 0.4F * selectAnim * cardAppear))
         );
      }

      if (press > 0.02F) {
         renderer.superellipseOutline(
            drawn.x(), drawn.y(), drawn.w(), drawn.h(), radius, 1.3F, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 150.0F * press))
         );
      }

      if (previewPath != null) {
         float size = Math.min(drawn.w() * 0.72F, drawn.h() * 0.62F) * (1.0F + Easing.clamp01(hoverAnim) * 0.06F);
         float cx = drawn.x() + drawn.w() * 0.5F;
         float cy = drawn.y() + drawn.h() * 0.40F;
         renderer.image(previewPath, cx - size * 0.5F, cy - size * 0.5F, size, size, this.alpha(ColorUtil.multiplyAlpha(-1, cardAppear)));
      }

      int textColor = this.alpha(
         ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, Easing.clamp01(hoverAnim)), Theme.ACCENT, selectAnim)
      );
      float textY = previewPath == null ? drawn.y() + drawn.h() * 0.5F - 5.0F : drawn.y() + drawn.h() - 14.0F;
      this.centeredText(
         renderer,
         Fonts.REGULAR,
         this.clip(title, 8.5F, drawn.w() - 8.0F),
         new ClickGuiScreen.Rect(drawn.x(), textY, drawn.w(), 12.0F),
         8.5F,
         textColor
      );
   }

   private void drawCosmeticPreview(Renderer2D renderer, ClickGuiScreen.Rect panel) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null) {
         return;
      }

      EntityRenderState state = minecraft.getEntityRenderDispatcher().extractEntity(minecraft.player, 1.0F);
      if (!(state instanceof LivingEntityRenderState living)) {
         return;
      }

      living.isInvisible = false;
      living.bodyRot = 180.0F;
      living.yRot = 0.0F;
      living.xRot = 0.0F;
      if (living.scale != 0.0F) {
         living.boundingBoxWidth /= living.scale;
         living.boundingBoxHeight /= living.scale;
      }

      living.scale = 1.0F;
      float x0 = panel.x() + 10.0F;
      float y0 = panel.y() + 44.0F;
      float x1 = panel.x() + panel.w() - 10.0F;
      float y1 = panel.y() + panel.h() - 12.0F;
      float previewScale = Math.min(x1 - x0, y1 - y0) * 0.33F;
      Vector3f translation = new Vector3f(0.0F, living.boundingBoxHeight * 0.5F + 0.0625F, 0.0F);
      Quaternionf rotation = new Quaternionf()
         .rotateZ((float) Math.PI)
         .mul(new Quaternionf().rotateY((float)Math.toRadians(this.cosmeticPreviewYaw)));
      renderer.extractor()
         .entity(
            state,
            previewScale,
            translation,
            rotation,
            null,
            Math.round(x0 * SCALE),
            Math.round(y0 * SCALE),
            Math.round(x1 * SCALE),
            Math.round(y1 * SCALE)
         );
   }

   private void drawAppSetting(
      Renderer2D renderer,
      float x,
      float y,
      float w,
      String title,
      float value,
      float min,
      float max,
      ClickGuiScreen.SlotType type,
      String display,
      int mouseX,
      int mouseY
   ) {
      this.text(renderer, Fonts.MEDIUM, title, x, y, 10.0F, this.alpha(Theme.TEXT_PRIMARY));
      this.text(renderer, Fonts.REGULAR, display, x + w - Fonts.REGULAR.width(display, 8.0F), y, 8.0F, this.alpha(Theme.TEXT_SECONDARY));
      this.drawAppSlider(renderer, new ClickGuiScreen.Rect(x, y + 13.0F, w, 16.0F), value, min, max, type, mouseX, mouseY, display);
   }

   private void drawSelectButton(Renderer2D renderer, ClickGuiScreen.Rect rect, String value, boolean hovered, boolean open) {
      float hover = this.anim("select:" + rect.x() + ":" + rect.y()).spring(hovered ? 1.0F : 0.0F, 320.0F, 26.0F);
      float caretFlip = this.anim("caret_select:" + rect.x() + ":" + rect.y()).spring(open ? 1.0F : 0.0F, 320.0F, 26.0F);
      int fill = ColorUtil.lerp(Theme.FIELD, Theme.ACCENT_SOFT_STRONG, Easing.clamp01(hover));
      int border = ColorUtil.lerp(Theme.FIELD_BORDER, Theme.ACCENT, Easing.clamp01(hover) * 0.55F);
      renderer.rounded(rect.x(), rect.y(), rect.w(), rect.h(), 7.0F, this.alpha(border));
      renderer.rounded(rect.x() + 1.0F, rect.y() + 1.0F, rect.w() - 2.0F, rect.h() - 2.0F, 6.0F, this.alpha(fill));
      this.text(
         renderer,
         Fonts.REGULAR,
         value,
         rect.x() + 9.0F,
         rect.y() + rect.h() * 0.5F,
         8.5F,
         this.alpha(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, Easing.clamp01(hover)))
      );
      this.drawTinyCaret(renderer, rect.x() + rect.w() - 12.0F, rect.y() + rect.h() * 0.5F, this.alpha(Theme.TEXT_MUTED), Easing.clamp01(caretFlip));
   }

   private void drawAccountDropdown(Renderer2D renderer, ClickGuiScreen.Rect anchor, int mouseX, int mouseY) {
      float open = Easing.outExpo(this.anim("account_dropdown").update(this.accountDropdownOpen ? 1.0F : 0.0F, 13.0F));
      if (!(open < 0.01F)) {
         List<AccountManager.Account> accounts = AccountManager.INSTANCE.accounts();
         int visible = Math.min(accounts.size(), 6);
         int maxFirst = Math.max(0, accounts.size() - visible);
         int first = Math.max(0, Math.min(maxFirst, Math.round(this.accountDropdownScroll)));
         float popupW = 210.0F;
         float outerPad = 10.0F;
         float headerH = 30.0F;
         float rowH = 28.0F;
         float rowGap = 3.0F;
         float contentH = Math.max(1, visible) * 28.0F + Math.max(0, visible - 1) * 3.0F;
         float fullPopupH = 47.0F + contentH + 10.0F;
         float popupX = anchor.x();
         float belowY = anchor.y() + anchor.h() + 6.0F;
         float popupY = belowY + fullPopupH > this.winY + this.winH - 8.0F ? anchor.y() - 6.0F - fullPopupH : belowY;
         float popupH = fullPopupH * open;
         renderer.overlayBlurRect(popupX, popupY, 210.0F, popupH, 11.0F, 8.0F, this.alpha(ColorUtil.rgba(10, 11, 14, 150), open));
         renderer.pushScissor(popupX, popupY, 210.0F, popupH);
         this.text(renderer, Fonts.MEDIUM, "Альты", popupX + 10.0F, popupY + 10.0F + 15.0F, 10.0F, Theme.TEXT_PRIMARY);
         String count = Integer.toString(accounts.size());
         float countX = popupX + 10.0F + Fonts.MEDIUM.width("Альты", 10.0F) + 7.0F;
         renderer.rounded(countX, popupY + 14.0F, 18.0F, 14.0F, 7.0F, this.alpha(Theme.FIELD));
         this.centeredText(renderer, Fonts.MEDIUM, count, new ClickGuiScreen.Rect(countX, popupY + 14.0F, 18.0F, 14.0F), 7.5F, Theme.TEXT_MUTED);
         ClickGuiScreen.Rect sync = new ClickGuiScreen.Rect(popupX + 210.0F - 10.0F - 86.0F, popupY + 12.0F, 42.0F, 18.0F);
         ClickGuiScreen.Rect add = new ClickGuiScreen.Rect(popupX + 210.0F - 10.0F - 40.0F, popupY + 12.0F, 18.0F, 18.0F);
         ClickGuiScreen.Rect random = new ClickGuiScreen.Rect(popupX + 210.0F - 10.0F - 18.0F, popupY + 12.0F, 18.0F, 18.0F);
         boolean syncHover = sync.contains(mouseX, mouseY);
         boolean addHover = add.contains(mouseX, mouseY);
         boolean randomHover = random.contains(mouseX, mouseY);
         renderer.rounded(sync.x(), sync.y(), sync.w(), sync.h(), 6.0F, this.alpha(syncHover ? Theme.ACCENT_SOFT_STRONG : Theme.FIELD));
         renderer.rounded(add.x(), add.y(), add.w(), add.h(), 6.0F, this.alpha(addHover ? Theme.ACCENT_SOFT_STRONG : Theme.FIELD));
         renderer.rounded(random.x(), random.y(), random.w(), random.h(), 6.0F, this.alpha(randomHover ? Theme.ACCENT_SOFT_STRONG : Theme.FIELD));
         this.centeredText(renderer, Fonts.MEDIUM, "IAS", sync, 7.5F, AccountManager.INSTANCE.iasAvailable() ? Theme.ACCENT : Theme.TEXT_MUTED);
         this.centeredText(renderer, Fonts.MEDIUM, "+", add, 12.0F, addHover ? Theme.ACCENT : Theme.TEXT_PRIMARY);
         this.centeredText(renderer, Fonts.MEDIUM, "R", random, 8.0F, randomHover ? Theme.ACCENT : Theme.TEXT_PRIMARY);
         renderer.rect(popupX + 10.0F, popupY + 10.0F + 30.0F + 3.0F, 190.0F, 1.0F, this.alpha(Theme.DIVIDER));
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, sync, "sync_ias", null));
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, add, "add_account", null));
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, random, "random_account", null));

         for (int i = 0; i < visible; i++) {
            AccountManager.Account acc = accounts.get(first + i);
            ClickGuiScreen.Rect row = new ClickGuiScreen.Rect(popupX + 10.0F, popupY + 10.0F + 30.0F + 7.0F + i * 31.0F, 190.0F, 28.0F);
            ClickGuiScreen.Rect delete = new ClickGuiScreen.Rect(row.x() + row.w() - 24.0F, row.y() + 3.0F, 22.0F, 22.0F);
            boolean active = acc.username().equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
            boolean rowHover = row.contains(mouseX, mouseY);
            renderer.rounded(row.x(), row.y(), row.w(), row.h(), 7.0F, this.alpha(active ? Theme.ACCENT_SOFT_STRONG : (rowHover ? Theme.FIELD : Theme.SIDEBAR)));
            this.text(
               renderer, Fonts.REGULAR, acc.favorite() ? "*" : "", row.x() + 9.0F, row.y() + row.h() * 0.5F, 8.0F, acc.favorite() ? -10929 : Theme.TEXT_MUTED
            );
            this.text(
               renderer,
               Fonts.REGULAR,
               this.clip(acc.username(), 9.5F, row.w() - 47.0F),
               row.x() + 22.0F,
               row.y() + row.h() * 0.5F,
               9.5F,
               active ? Theme.ACCENT : Theme.TEXT_SECONDARY
            );
            boolean deleteHover = delete.contains(mouseX, mouseY);
            renderer.rounded(delete.x(), delete.y(), delete.w(), delete.h(), 6.0F, this.alpha(deleteHover ? ColorUtil.rgba(255, 100, 100, 30) : Theme.FIELD));
            this.drawTrashBin(renderer, delete.x() + 6.0F, delete.y() + 11.0F, deleteHover ? ColorUtil.rgba(255, 100, 100, 255) : Theme.TEXT_MUTED);
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.ACCOUNT_LOGIN, row, acc.username(), null));
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.ACCOUNT_DEL, delete, acc.username(), null));
         }

         renderer.popScissor();
      }
   }

   private void drawAccountAddDialog(Renderer2D renderer, int mouseX, int mouseY) {
      float rawProgress = this.anim("account_create_dialog").update(this.addingAccount ? 1.0F : 0.0F, 15.0F);
      if (!(rawProgress < 0.01F)) {
         float progress = Math.min(1.0F, Easing.outBack(rawProgress));
         float fade = Math.min(1.0F, progress * 1.35F);
         float scale = 0.9F + progress * 0.1F;
         renderer.superellipse(this.winX, this.winY, this.winW, this.winH, 26.0F, this.alpha(ColorUtil.rgba(0, 0, 0, 140), fade));
         float mw = 220.0F * scale;
         float mh = 110.0F * scale;
         float mx = this.winX + (this.winW - mw) * 0.5F;
         float my = this.winY + (this.winH - mh) * 0.5F + (1.0F - progress) * -10.0F;
         renderer.overlayBlurRect(mx, my, mw, mh, 12.0F, 9.0F, this.alpha(ColorUtil.rgba(7, 9, 12, 104), fade));
         renderer.superellipse(mx, my, mw, mh, 12.0F, this.alpha(Theme.WINDOW_BORDER, fade));
         this.text(renderer, Fonts.MEDIUM, "Добавить аккаунт", mx + 16.0F * scale, my + 18.0F * scale, 12.0F * scale, this.alpha(Theme.TEXT_PRIMARY, fade));
         ClickGuiScreen.Rect input = new ClickGuiScreen.Rect(mx + 16.0F * scale, my + 34.0F * scale, mw - 32.0F * scale, 24.0F * scale);
         renderer.rounded(input.x(), input.y(), input.w(), input.h(), 6.0F, this.alpha(Theme.FIELD, fade));
         this.text(
            renderer,
            Fonts.REGULAR,
            this.newAccountName.isEmpty() ? "Никнейм..." : this.newAccountName,
            input.x() + 8.0F,
            input.y() + input.h() * 0.5F,
            10.0F * scale,
            this.alpha(this.newAccountName.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY, fade)
         );
         if (!this.newAccountName.isEmpty()) {
            float caretAlpha = 120.0F + 110.0F * (float)Math.sin(System.currentTimeMillis() * 0.006);
            float caretX = input.x() + 8.0F + Fonts.REGULAR.width(this.newAccountName, 10.0F) + 1.5F;
            renderer.rect(caretX, input.y() + 6.0F, 1.2F, input.h() - 12.0F, this.alpha(Theme.ACCENT, fade * caretAlpha / 255.0F));
         }

         ClickGuiScreen.Rect add = new ClickGuiScreen.Rect(mx + 16.0F * scale, my + 72.0F * scale, 86.0F * scale, 22.0F * scale);
         ClickGuiScreen.Rect cancel = new ClickGuiScreen.Rect(mx + mw - 102.0F * scale, my + 72.0F * scale, 86.0F * scale, 22.0F * scale);
         this.drawManagerButton(renderer, add, "Добавить", "press:ACCOUNT_ADD", mouseX, mouseY, true, fade);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.ACCOUNT_ADD, add, null, null));
         this.drawManagerButton(renderer, cancel, "Отмена", "press:cancelacc", mouseX, mouseY, false, fade);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, cancel, "cancel_add", null));
      }
   }

   private void drawManagerButton(
      Renderer2D renderer, ClickGuiScreen.Rect rect, String text, String impulseKey, int mouseX, int mouseY, boolean accentHover, float gate
   ) {
      boolean hovered = rect.contains(mouseX, mouseY);
      float hoverAnim = this.anim("hov:" + impulseKey).spring(hovered ? 1.0F : 0.0F, 320.0F, 26.0F);
      float press = this.impulseValue(impulseKey);
      ClickGuiScreen.Rect pressedRect = deflated(rect, press * 1.4F);
      renderer.rounded(
         pressedRect.x(),
         pressedRect.y(),
         pressedRect.w(),
         pressedRect.h(),
         5.0F,
         this.alpha(
            ColorUtil.multiplyAlpha(
               ColorUtil.lerp(
                  Theme.FIELD, accentHover ? Theme.ACCENT_SOFT_STRONG : ColorUtil.rgba(255, 255, 255, 15), Math.max(Easing.clamp01(hoverAnim), press * 0.8F)
               ),
               Math.max(0.15F, gate)
            )
         )
      );
      float tw = Fonts.MEDIUM.width(text, 9.0F);
      this.text(
         renderer,
         Fonts.MEDIUM,
         text,
         pressedRect.x() + (pressedRect.w() - tw) * 0.5F,
         pressedRect.y() + pressedRect.h() * 0.5F + press * 0.5F,
         9.0F,
         this.alpha(ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.ACCENT, Math.max(Easing.clamp01(hoverAnim), press)), gate))
      );
   }

   private void drawSettingsCard(Renderer2D renderer, float x, float y, float w, float h, float alpha) {
      renderer.superellipse(x, y, w, h, 10.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.CARD, alpha)));
   }

   private void drawLanguageMenu(Renderer2D renderer, ClickGuiScreen.Rect anchor, int mouseX, int mouseY, float openValue, float rawOpen) {
      float menuW = 116.0F;
      float fullH = 54.0F;
      float menuH = Math.max(2.0F, fullH * openValue);
      float mx = anchor.x() + anchor.w() - menuW;
      float my = anchor.y() + anchor.h() + 5.0F - (1.0F - openValue) * 5.0F;
      int panelColor = this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(7, 7, 7, 185), openValue));
      renderer.overlayBlurRect(mx, my, menuW, menuH, 11.0F, ClientSettings.blurStrength(), panelColor);
      if (!(openValue < 0.05F)) {
         renderer.pushScissor(mx, my, menuW, menuH);
         ClickGuiScreen.Rect russian = new ClickGuiScreen.Rect(mx + 5.0F, my + 4.0F, menuW - 10.0F, 21.0F);
         ClickGuiScreen.Rect english = new ClickGuiScreen.Rect(mx + 5.0F, my + 28.0F, menuW - 10.0F, 21.0F);
         this.drawLanguageOption(renderer, russian, ClientSettings.Language.RUSSIAN, "Русский", mouseX, mouseY, rawOpen, 0);
         this.drawLanguageOption(renderer, english, ClientSettings.Language.ENGLISH, "English", mouseX, mouseY, rawOpen, 1);
         renderer.popScissor();
      }
   }

   private void drawLanguageOption(
      Renderer2D renderer, ClickGuiScreen.Rect rect, ClientSettings.Language option, String value, int mouseX, int mouseY, float rawOpen, int index
   ) {
      boolean active = ClientSettings.language() == option;
      float itemReveal = Easing.outCubic(Motion.revealIndexed(rawOpen, index, 2, 0.45F));
      if (!(itemReveal < 0.01F)) {
         float itemYOffset = (1.0F - itemReveal) * 6.0F;
         ClickGuiScreen.Rect revealedRect = new ClickGuiScreen.Rect(rect.x(), rect.y() + itemYOffset, rect.w(), rect.h());
         boolean hover = revealedRect.contains(mouseX, mouseY);
         float hoverValue = this.anim("language:" + option.name()).spring(hover && !active ? 1.0F : 0.0F, 320.0F, 26.0F);
         int background = active ? Theme.ACCENT_SOFT_STRONG : ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, Easing.clamp01(hoverValue) * 0.07F);
         renderer.rounded(
            revealedRect.x(), revealedRect.y(), revealedRect.w(), revealedRect.h(), 7.0F, this.alpha(ColorUtil.multiplyAlpha(background, itemReveal))
         );
         if (active) {
            renderer.rounded(
               revealedRect.x() + 2.5F,
               revealedRect.y() + 6.0F,
               2.0F,
               revealedRect.h() - 12.0F,
               1.0F,
               this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, itemReveal))
            );
         }

         int color = active ? Theme.ACCENT : ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, Easing.clamp01(hoverValue));
         FontRenderer optionFont = option == ClientSettings.Language.RUSSIAN ? Fonts.REGULAR : (active ? Fonts.MEDIUM : Fonts.REGULAR);
         this.text(renderer, optionFont, value, revealedRect.x() + 8.0F, revealedRect.y() + 10.5F, 8.5F, this.alpha(ColorUtil.multiplyAlpha(color, itemReveal)));
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.APP_LANGUAGE, revealedRect, option, null));
      }
   }

   private void drawAppSlider(
      Renderer2D renderer, ClickGuiScreen.Rect rect, float value, float min, float max, ClickGuiScreen.SlotType type, int mouseX, int mouseY, String display
   ) {
      float fraction = Math.max(0.0F, Math.min(1.0F, (value - min) / (max - min)));
      int dragFlag = type == ClickGuiScreen.SlotType.APP_BLUR
         ? 1
         : (type == ClickGuiScreen.SlotType.APP_DENSITY ? 2 : (type == ClickGuiScreen.SlotType.APP_SCALE ? 3 : 4));
      boolean dragging = this.draggingAppSlider == dragFlag;
      this.drawPillSlider(renderer, rect, fraction, "app_slider:" + type.name(), "appsl_hov:" + type.name(), rect.contains(mouseX, mouseY), dragging);
      this.slots.add(new ClickGuiScreen.Slot(type, new ClickGuiScreen.Rect(rect.x(), rect.y() - 8.0F, rect.w(), rect.h() + 8.0F), new float[]{min, max}, null));
   }

   private void drawPillSlider(
      Renderer2D renderer, ClickGuiScreen.Rect rect, float fraction, String animKey, String hoverKey, boolean hovered, boolean dragging
   ) {
      Animation fractionAnim = this.anim(animKey);
      float visualFraction = Easing.clamp01(fractionAnim.spring(fraction, 320.0F, 26.0F, 0.016666668F));
      float hover = Easing.clamp01(this.anim(hoverKey).spring(!hovered && !dragging ? 0.0F : 1.0F, 320.0F, 26.0F));
      float trackH = 4.0F + hover * 1.0F;
      float trackY = rect.y() + (rect.h() - trackH) * 0.5F;
      float trackR = trackH * 0.5F;
      renderer.rounded(rect.x(), trackY, rect.w(), trackH, trackR, this.alpha(ColorUtil.lerp(Theme.CHIP, ColorUtil.rgba(255, 255, 255, 12), hover)));
      float filled = rect.w() * visualFraction;
      if (filled > 0.0F) {
         renderer.rounded(rect.x(), trackY, Math.max(filled, trackH), trackH, trackR, this.alpha(Theme.ACCENT));
      }
   }

   private void drawPerformanceMenu(Renderer2D renderer, ClickGuiScreen.Rect anchor, int mouseX, int mouseY, float openValue, float rawOpen) {
      float w = 116.0F;
      float h = Math.max(2.0F, 54.0F * openValue);
      float x = anchor.x() + anchor.w() - w;
      float y = anchor.y() + anchor.h() + 5.0F - (1.0F - openValue) * 5.0F;
      int tint = this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(18, 19, 22, 178), openValue));
      renderer.overlayBlurRect(x, y, w, h, 11.0F, ClientSettings.blurStrength(), tint);
      if (!(openValue < 0.05F)) {
         renderer.pushScissor(x, y, w, h);
         this.drawPerformanceOption(renderer, new ClickGuiScreen.Rect(x + 5.0F, y + 4.0F, w - 10.0F, 21.0F), false, "Quality", mouseX, mouseY, rawOpen, 0);
         this.drawPerformanceOption(renderer, new ClickGuiScreen.Rect(x + 5.0F, y + 28.0F, w - 10.0F, 21.0F), true, "FPS Boost", mouseX, mouseY, rawOpen, 1);
         renderer.popScissor();
      }
   }

   private void drawPerformanceOption(
      Renderer2D renderer, ClickGuiScreen.Rect rect, boolean boost, String label, int mouseX, int mouseY, float rawOpen, int index
   ) {
      boolean active = ClientSettings.fpsBoost() == boost;
      float itemReveal = Easing.outCubic(Motion.revealIndexed(rawOpen, index, 2, 0.45F));
      if (!(itemReveal < 0.01F)) {
         float itemYOffset = (1.0F - itemReveal) * 6.0F;
         ClickGuiScreen.Rect revealedRect = new ClickGuiScreen.Rect(rect.x(), rect.y() + itemYOffset, rect.w(), rect.h());
         float hover = this.anim("performance:" + boost).spring(revealedRect.contains(mouseX, mouseY) && !active ? 1.0F : 0.0F, 320.0F, 26.0F);
         renderer.rounded(
            revealedRect.x(),
            revealedRect.y(),
            revealedRect.w(),
            revealedRect.h(),
            7.0F,
            this.alpha(
               ColorUtil.multiplyAlpha(
                  active ? Theme.ACCENT_SOFT_STRONG : ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, Easing.clamp01(hover) * 0.07F), itemReveal
               )
            )
         );
         if (active) {
            renderer.rounded(
               revealedRect.x() + 2.5F,
               revealedRect.y() + 6.0F,
               2.0F,
               revealedRect.h() - 12.0F,
               1.0F,
               this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, itemReveal))
            );
         }

         this.text(
            renderer,
            active ? Fonts.MEDIUM : Fonts.REGULAR,
            label,
            revealedRect.x() + 8.0F,
            revealedRect.y() + 10.5F,
            8.5F,
            this.alpha(
               ColorUtil.multiplyAlpha(active ? Theme.ACCENT : ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, Easing.clamp01(hover)), itemReveal)
            )
         );
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.APP_PERFORMANCE, revealedRect, boost, null));
      }
   }

   private void drawThemesGrid(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float alpha) {
      Theme.ThemePreset[] presets = Theme.ThemePreset.values();
      int columns = 3;
      float cardW = (w - 28.0F - 12.0F * (columns - 1)) / columns;
      float cardH = 92.0F;

      for (int i = 0; i < presets.length; i++) {
         Theme.ThemePreset preset = presets[i];
         int col = i % columns;
         int row = i / columns;
         float cx = x + 14.0F + col * (cardW + 12.0F);
         float cy = y + 14.0F + row * (cardH + 12.0F) - this.scroll;
         this.drawThemeCard(renderer, preset, cx, cy, cardW, cardH, mouseX, mouseY, alpha);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.THEME_PRESET, new ClickGuiScreen.Rect(cx, cy, cardW, cardH), preset, null));
      }

      int rows = (presets.length + columns - 1) / columns;
      this.contentHeight = 28.0F + rows * cardH + (rows - 1) * 12.0F;
   }

   private void drawThemeCard(Renderer2D renderer, Theme.ThemePreset preset, float cx, float cy, float w, float h, int mouseX, int mouseY, float alpha) {
      boolean active = Theme.currentTheme == preset;
      boolean hover = mouseX >= cx && mouseX <= cx + w && mouseY >= cy && mouseY <= cy + h;
      float hoverVal = this.anim("theme_hov:" + preset.name()).update(hover ? 1.0F : 0.0F, 12.0F);
      int borderColor = active ? preset.accent : ColorUtil.lerp(Theme.CARD_BORDER, ColorUtil.multiplyAlpha(preset.accent, 0.4F), hoverVal);
      int bg = ColorUtil.multiplyAlpha(Theme.CARD, alpha);
      renderer.rounded(cx, cy, w, h, 8.0F, this.alpha(borderColor));
      renderer.rounded(cx + 1.0F, cy + 1.0F, w - 2.0F, h - 2.0F, 7.0F, this.alpha(bg));
      float guiX = cx + 8.0F;
      float guiY = cy + 8.0F;
      float guiW = w - 16.0F;
      float guiH = h - 24.0F;
      renderer.rounded(guiX, guiY, guiW, guiH, 4.0F, this.alpha(ColorUtil.rgba(10, 10, 12, 255)));
      float sbW = guiW * 0.28F;
      renderer.rounded(guiX, guiY, sbW, guiH, 4.0F, this.alpha(ColorUtil.rgba(14, 15, 17, 255)));
      renderer.rect(guiX + 2.0F, guiY + 10.0F, 1.5F, 6.0F, this.alpha(preset.accent));

      for (int j = 0; j < 3; j++) {
         renderer.rect(guiX + 6.0F, guiY + 10.0F + j * 4.0F, sbW - 9.0F, 1.0F, this.alpha(ColorUtil.rgba(255, 255, 255, 20)));
      }

      float ccX = guiX + sbW + 4.0F;
      float ccW = guiW - sbW - 8.0F;
      renderer.rounded(ccX, guiY + 4.0F, ccW, 16.0F, 2.0F, this.alpha(ColorUtil.rgba(13, 14, 16, 255)));
      renderer.rounded(ccX, guiY + 22.0F, ccW, 16.0F, 2.0F, this.alpha(ColorUtil.rgba(13, 14, 16, 255)));
      renderer.rect(ccX + 4.0F, guiY + 7.0F, 12.0F, 1.5F, this.alpha(ColorUtil.rgba(255, 255, 255, 60)));
      renderer.rect(ccX + 4.0F, guiY + 25.0F, 16.0F, 1.5F, this.alpha(ColorUtil.rgba(255, 255, 255, 60)));
      renderer.rounded(ccX + ccW - 8.0F, guiY + 7.0F, 4.0F, 4.0F, 2.0F, this.alpha(preset.accent));
      renderer.rounded(ccX + ccW - 8.0F, guiY + 25.0F, 4.0F, 4.0F, 2.0F, this.alpha(ColorUtil.rgba(255, 255, 255, 30)));
      float textY = cy + h - 11.0F;
      this.text(renderer, Fonts.MEDIUM, preset.name, cx + 8.0F, textY, 8.5F, active ? preset.accent : Theme.TEXT_PRIMARY);
      float radioX = cx + w - 14.0F;
      float radioY = cy + h - 14.0F;
      int radioColor = active ? preset.accent : ColorUtil.rgba(255, 255, 255, 30);
      renderer.rounded(radioX, radioY, 8.0F, 8.0F, 4.0F, this.alpha(radioColor));
      if (active) {
         renderer.rounded(radioX + 2.0F, radioY + 2.0F, 4.0F, 4.0F, 2.0F, this.alpha(Theme.TEXT_PRIMARY));
      }
   }

   private float measureSettingsContentHeight(Module module) {
      float totalH = 0.0F;
      String lastSection = "";
      String description = module.description();

      if (description != null && !description.isBlank()) {
         totalH += this.wrapDescription(description).size() * 11.0F + 14.0F;
      }

      for (Setting<?> setting : module.settings()) {
         if (setting.visible()) {
            if (!setting.section().isEmpty() && !setting.section().equals(lastSection)) {
               totalH += 18.0F;
               lastSection = setting.section();
            }

            if (setting instanceof SliderSetting) {
               totalH += 34.0F;
            } else {
               totalH += 26.0F;
            }
         }
      }

      return totalH;
   }

   private List<String> wrapDescription(String text) {
      List<String> lines = new ArrayList<>();
      if (text == null || text.isEmpty()) {
         return lines;
      }

      float maxWidth = 230.0F - 12.0F * 2.0F - 4.0F;
      StringBuilder line = new StringBuilder();

      for (String word : text.trim().split("\\s+")) {
         String candidate = line.length() == 0 ? word : line + " " + word;
         if (line.length() > 0 && Fonts.REGULAR.width(candidate, 8.0F) > maxWidth) {
            lines.add(line.toString());
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(candidate);
         }
      }

      if (line.length() > 0) {
         lines.add(line.toString());
      }

      return lines;
   }

   private float settingsViewportHeight() {
      return Math.max(1.0F, this.settingsWinH - 30.0F - 10.0F);
   }

   private float maxSettingsWindowHeight() {
      float screenH = this.height > 0 ? this.height / SCALE : 280.0F;
      return Math.min(280.0F, Math.max(72.0F, screenH - 24.0F));
   }

   private void refreshSettingsWindowSize() {
      if (this.activeSettingsModule != null) {
         float content = this.measureSettingsContentHeight(this.activeSettingsModule);
         float desired = content + 30.0F + 10.0F;
         this.settingsWinH = Math.min(this.maxSettingsWindowHeight(), Math.max(72.0F, desired));
         this.clampSettingsWindowPosition();
      }
   }

   private void clampSettingsWindowPosition() {
      if (this.width > 0 && this.height > 0) {
         float maxW = this.width / SCALE;
         float maxH = this.height / SCALE;
         this.settingsWinX = Math.max(8.0F, Math.min(maxW - 230.0F - 8.0F, this.settingsWinX));
         this.settingsWinY = Math.max(8.0F, Math.min(maxH - this.settingsWinH - 8.0F, this.settingsWinY));
         this.targetFinalWinX = Math.max(8.0F, Math.min(maxW - 230.0F - 8.0F, this.targetFinalWinX));
         this.targetFinalWinY = Math.max(8.0F, Math.min(maxH - this.settingsWinH - 8.0F, this.targetFinalWinY));
      }
   }

   private void clampTargetSettingsWindowPosition() {
      if (this.width > 0 && this.height > 0) {
         float maxW = this.width / SCALE;
         float maxH = this.height / SCALE;
         this.targetSettingsWinX = Math.max(8.0F, Math.min(maxW - 230.0F - 8.0F, this.targetSettingsWinX));
         this.targetSettingsWinY = Math.max(8.0F, Math.min(maxH - this.settingsWinH - 8.0F, this.targetSettingsWinY));
      }
   }

   private void openOrToggleSettings(Module module, double mx, double my) {
      this.activeColorPicker = null;
      this.activeModeDropdown = null;
      this.activeModeAnchor = null;
      this.activeMultiDropdown = null;
      this.activeMultiAnchor = null;
      if (this.activeSettingsModule == module) {
         this.activeSettingsModule = null;
         this.draggingSettings = false;
      } else if (module.hasSettings()) {
         this.activeSettingsModule = module;
         this.settingsScroll = 0.0F;
         this.settingsScrollTarget = 0.0F;
         this.refreshSettingsWindowSize();
         double spawnX = mx - 115.0;
         double spawnY = my - 16.0;
         float maxW = this.width / SCALE;
         float maxH = this.height / SCALE;
         float initX = (float)Math.max(8.0, Math.min(maxW - 230.0F - 8.0F, spawnX));
         float initY = (float)Math.max(8.0, Math.min(maxH - this.settingsWinH - 8.0F, spawnY));
         this.settingsWinX = initX;
         this.settingsWinY = initY;
         this.targetFinalWinX = initX;
         this.targetFinalWinY = initY;
         this.targetSettingsWinX = initX;
         this.targetSettingsWinY = initY;
         this.smoothDragX = initX;
         this.smoothDragY = initY;
         this.origSettingsWinX = initX;
         this.origSettingsWinY = initY;
         this.dragFade.set(0.0F);
      }
   }

   private boolean isInsideSettingsWindow(double scaledX, double scaledY) {
      return this.activeSettingsModule == null
         ? false
         : scaledX >= this.settingsWinX
            && scaledX <= this.settingsWinX + 230.0F
            && scaledY >= this.settingsWinY
            && scaledY <= this.settingsWinY + this.settingsWinH;
   }

   private void drawSettingsDragPreview(Renderer2D renderer, int mouseX, int mouseY, float openVal) {
      if (this.activeSettingsModule != null) {
         float sx = this.settingsWinX;
         float sy = this.settingsWinY;
         float sw = 230.0F;
         float sh = this.settingsWinH;
         float tx = this.smoothDragX;
         float ty = this.smoothDragY;
         int dotColor = ColorUtil.rgba(255, 255, 255, Math.round(180.0F * openVal));
         float step = 6.0F;
         float dotRadius = 1.25F;
         renderer.dottedLine(sx, sy, tx, ty, step, dotRadius, dotColor);
         renderer.dottedLine(sx + sw, sy, tx + sw, ty, step, dotRadius, dotColor);
         renderer.dottedLine(sx, sy + sh, tx, ty + sh, step, dotRadius, dotColor);
         renderer.dottedLine(sx + sw, sy + sh, tx + sw, ty + sh, step, dotRadius, dotColor);
         float radius = 12.0F;
         int previewBg = ColorUtil.rgba(10, 11, 15, Math.round(55.0F * openVal));
         int previewBorder = ColorUtil.rgba(255, 255, 255, Math.round(200.0F * openVal));
         renderer.superellipse(tx, ty, sw, sh, radius, previewBg);
         renderer.superellipseOutline(tx, ty, sw, sh, radius, 1.5F, previewBorder);
         renderer.superellipseOutline(tx + 4.0F, ty + 4.0F, sw - 8.0F, sh - 8.0F, radius - 3.0F, 1.5F, previewBorder);
         String cancelText = ClientSettings.language() == ClientSettings.Language.RUSSIAN ? "Нажмите ПКМ для отмены действия." : "Press RMB to cancel action.";
         float pillTextW = Fonts.REGULAR.width(cancelText, 8.5F);
         float pillW = pillTextW + 24.0F;
         float pillH = 22.0F;
         float pillX = tx + (sw - pillW) * 0.5F;
         float pillY = ty + sh + 10.0F;
         int pillBg = ColorUtil.rgba(12, 13, 17, Math.round(230.0F * openVal));
         int pillBorder = ColorUtil.rgba(255, 255, 255, Math.round(25.0F * openVal));
         renderer.superellipse(pillX, pillY, pillW, pillH, 9.0F, pillBg);
         renderer.superellipseOutline(pillX, pillY, pillW, pillH, 9.0F, 1.0F, pillBorder);
         this.text(renderer, Fonts.REGULAR, cancelText, pillX + 12.0F, pillY + pillH * 0.5F, 8.5F, ColorUtil.rgba(240, 240, 245, Math.round(240.0F * openVal)));
      }
   }

   private void drawSettingsWindow(Renderer2D renderer, int mouseX, int mouseY, float openVal) {
      if (this.activeSettingsModule != null) {
         this.refreshSettingsWindowSize();
         float winAlpha = openVal;
         if (this.settingsWinX == -1.0F) {
            this.settingsWinX = this.winX + (this.winW - 230.0F) * 0.5F;
            this.settingsWinY = this.winY + (this.winH - this.settingsWinH) * 0.5F;
            this.targetFinalWinX = this.settingsWinX;
            this.targetFinalWinY = this.settingsWinY;
            this.targetSettingsWinX = this.settingsWinX;
            this.targetSettingsWinY = this.settingsWinY;
            this.smoothDragX = this.settingsWinX;
            this.smoothDragY = this.settingsWinY;
            this.clampSettingsWindowPosition();
         }

         float drawY = this.settingsWinY + 12.0F * (1.0F - winAlpha);
         float radius = 16.0F;
         float rawOpen = this.settingsOpen.value();
         renderer.shadow(this.settingsWinX, drawY, 230.0F, this.settingsWinH, radius, 16.0F, this.alpha(ColorUtil.rgba(0, 0, 0, 150), winAlpha));
         int bg = ColorUtil.rgba(18, 19, 25, Math.round(235.0F * winAlpha));
         float blurStrength = Math.max(16.0F, ClientSettings.blurStrength() * (1.0F + 0.7F * (1.0F - Easing.outCubic(rawOpen))));
         renderer.overlayBlurRect(this.settingsWinX, drawY, 230.0F, this.settingsWinH, radius, blurStrength, bg);
         renderer.roundedOutline(this.settingsWinX, drawY, 230.0F, this.settingsWinH, radius, 1.0F, this.alpha(ColorUtil.rgba(255, 255, 255, 12), winAlpha));
         String title = this.activeSettingsModule.name();
         float headerReveal = Easing.outCubic(Motion.reveal(rawOpen, 0.05F, 0.35F));
         this.text(
            renderer,
            Fonts.MEDIUM,
            title,
            this.settingsWinX + 14.0F + (1.0F - headerReveal) * -6.0F,
            drawY + 16.0F,
            11.0F,
            this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_PRIMARY, headerReveal))
         );
         ClickGuiScreen.Rect closeBtn = new ClickGuiScreen.Rect(this.settingsWinX + 230.0F - 26.0F, drawY + 6.0F, 16.0F, 16.0F);
         boolean closeHover = closeBtn.contains(mouseX, mouseY);
         float closeAnim = this.anim("settings_close_btn").spring(closeHover ? 1.0F : 0.0F, 320.0F, 26.0F);
         float closePress = this.impulseValue("press:setclose");
         float totalHover = Math.min(1.0F, closeAnim + closePress);
         if (totalHover > 0.01F) {
            renderer.rounded(
               closeBtn.x(),
               closeBtn.y(),
               closeBtn.w(),
               closeBtn.h(),
               4.0F,
               this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(18.0F * totalHover)), winAlpha)
            );
         }

         float cx = closeBtn.x() + closeBtn.w() * 0.5F;
         float cy = closeBtn.y() + closeBtn.h() * 0.5F;
         int closeColor = ColorUtil.lerp(Theme.TEXT_MUTED, -1, totalHover);
         int crossCol = this.alpha(closeColor, winAlpha);
         this.drawCloseCross(renderer, cx, cy, 9.0F, 1.2F, crossCol);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, closeBtn, "close_settings", null));
         ClickGuiScreen.Rect dragHeader = new ClickGuiScreen.Rect(this.settingsWinX, drawY, 202.0F, 26.0F);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, dragHeader, "module_move", this.activeSettingsModule));
         renderer.rect(this.settingsWinX + 1.0F, drawY + 29.0F, 228.0F, 1.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.DIVIDER, winAlpha)));
         float padding = 12.0F;
         float contentW = 230.0F - padding * 2.0F;
         float contentH = this.settingsViewportHeight();
         float totalH = this.measureSettingsContentHeight(this.activeSettingsModule);
         float maxScroll = Math.max(0.0F, totalH - contentH);
         boolean scissor = contentW > 0.5F && contentH > 0.5F;
         if (scissor) {
            renderer.pushScissor(this.settingsWinX + padding, drawY + 30.0F, contentW, contentH);
         }

         float prevAlpha = this.frameAlpha;
         this.frameAlpha = winAlpha;
          float currentY = drawY + 30.0F - this.settingsScroll;
          float contentLineX = this.settingsWinX + 14.0F;
          String lastSection = "";
          boolean drewAnyRow = false;
          String moduleDescription = this.activeSettingsModule.description();

          if (moduleDescription != null && !moduleDescription.isBlank()) {
             for (String descLine : this.wrapDescription(moduleDescription)) {
               this.text(renderer, Fonts.REGULAR, descLine, contentLineX, currentY + 5.0F, 8.0F, this.alpha(Theme.TEXT_MUTED));
               currentY += 11.0F;
            }

            currentY += 3.0F;
            renderer.rect(contentLineX, currentY, contentW - 4.0F, 1.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.DIVIDER, 0.6F)));
            currentY += 10.0F;
            drewAnyRow = false;
         }

          for (Setting<?> setting : this.activeSettingsModule.settings()) {
            if (setting.visible()) {
               if (!setting.section().isEmpty() && !setting.section().equals(lastSection)) {
                  this.text(
                     renderer, Fonts.REGULAR, setting.section().toUpperCase(Locale.ROOT), contentLineX, currentY + 7.0F, 7.5F, this.alpha(Theme.TEXT_MUTED)
                  );
                  currentY += 18.0F;
                  lastSection = setting.section();
                  drewAnyRow = false;
               }

               if (drewAnyRow) {
                  renderer.rect(contentLineX, currentY, contentW - 4.0F, 1.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.DIVIDER, 0.6F)));
               }

               currentY = this.drawSetting(renderer, setting, contentLineX - 4.0F, currentY, contentW + 2.0F, mouseX, mouseY);
               drewAnyRow = true;
            }
         }

         this.frameAlpha = prevAlpha;
         if (scissor) {
            renderer.popScissor();
         }

         if (totalH > contentH + 0.5F) {
            boolean awake = System.nanoTime() - this.settingsScrollActivityNanos < 900000000L;
            float sbAct = this.anim("sb_settings").update(awake ? 1.0F : 0.0F, 7.0F);
            if (sbAct > 0.02F) {
               float sbX = this.settingsWinX + 230.0F - 4.0F;
               float sbY = drawY + 30.0F;
               float sbW = 2.0F;
               float sbHeight = contentH;
               renderer.rounded(
                  sbX, sbY, sbW, sbHeight, 1.0F, this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(255, 255, 255, 10), winAlpha * (0.3F + 0.7F * sbAct)))
               );
               float thumbH = Math.max(12.0F, sbHeight * (contentH / Math.max(totalH, 1.0F)));
               float thumbY = sbY + Easing.clamp01(this.settingsScroll / Math.max(1.0F, totalH - contentH)) * (sbHeight - thumbH);
               float velStretch = Motion.velocityStretch((this.settingsScrollTarget - this.settingsScroll) * 2.6F, 1.0, 5.0F);
               renderer.rounded(
                  sbX,
                  thumbY - velStretch * 0.5F,
                  sbW,
                  thumbH + velStretch,
                  1.0F,
                  this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, winAlpha * (0.35F + 0.65F * sbAct)))
               );
            }
         }
      }
   }

   private void drawContent(Renderer2D renderer, int mouseX, int mouseY, float appear) {
      float x = this.winX + 172.0F;
      float y = this.winY + 50.0F;
      float w = this.winW - 172.0F;
      float h = this.winH - 50.0F;
      this.contentViewHeight = h - 14.0F;
      float scissorH = h - 8.0F;
      boolean scissor = w > 0.5F && scissorH > 0.5F;
      if (scissor) {
         renderer.pushScissor(x, y, w, scissorH);
      }

      float catAppear = this.categoryFade.update(1.0F, 10.0F);
      float pageSlide = (1.0F - Easing.outCubic(catAppear)) * this.categoryDirection * 24.0F;
      float pageX = x + pageSlide;
      if (this.selected == Category.SETTINGS) {
         this.drawSettingsPage(renderer, pageX, y, w, h, mouseX, mouseY, appear * catAppear);
         if (scissor) {
            renderer.popScissor();
         }
      } else if (this.selected == Category.EVENTS) {
         this.drawEventsPage(renderer, pageX, y, w, h, mouseX, mouseY, appear * catAppear);
         if (scissor) {
            renderer.popScissor();
         }
      } else if (this.selected == Category.SWORDS) {
         this.drawSwordsPage(renderer, pageX, y, w, h, mouseX, mouseY, appear * catAppear);
         if (scissor) {
            renderer.popScissor();
         }
      } else if (this.selected == Category.COSMETICS) {
         this.drawCosmeticsPage(renderer, pageX, y, w, h, mouseX, mouseY, appear * catAppear);
         if (scissor) {
            renderer.popScissor();
         }
      } else {
         List<Module> modules = this.modulesToShow();
         Map<String, List<Module>> groups = new LinkedHashMap<>();
         if (this.search.isBlank()) {
            for (String division : this.selected.divisions()) {
               groups.put(this.normalizeDivisionKey(division), new ArrayList<>());
            }
         }

         for (Module module : modules) {
            String key = this.normalizeDivisionKey(module.group());
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(module);
         }

         groups.entrySet().removeIf(entry -> entry.getValue().isEmpty());
         int columns = w >= 420.0F ? 2 : 1;
         float colW = (w - 28.0F - 12.0F * (columns - 1)) / columns;
         float[] colY = new float[columns];

         for (int i = 0; i < columns; i++) {
            colY[i] = y + 14.0F - this.scroll;
         }

         int groupIndex = 0;

         for (Entry<String, List<Module>> entry : groups.entrySet()) {
            int col = this.shortest(colY);
            float gx = pageX + 14.0F + col * (colW + 12.0F);
            float gh = this.groupHeight(entry.getKey(), entry.getValue());
            float groupAppear = (float)Math.min(1.0, Math.max(0.0, (appear - groupIndex * 0.04) / 0.8));
            groupAppear = Easing.outCubic(groupAppear) * catAppear;
            float groupOffset = (1.0F - groupAppear) * 14.0F;
            float groupAlpha = groupAppear;
            this.drawGroup(renderer, entry.getKey(), entry.getValue(), gx, colY[col] + groupOffset, colW, gh, mouseX, mouseY, groupAlpha, groupIndex > 0);
            colY[col] += gh + 12.0F;
            groupIndex++;
         }

         float maxY = colY[0];

         for (int i = 1; i < colY.length; i++) {
            maxY = Math.max(maxY, colY[i]);
         }

         this.contentHeight = maxY + this.scroll - (y + 14.0F);
         if (scissor) {
            renderer.popScissor();
         }

         this.drawMainScrollbar(renderer, x, y, w, h);
      }
   }

   private void drawMainScrollbar(Renderer2D renderer, float x, float y, float w, float h) {
      if (!(this.contentViewHeight <= 1.0F)) {
         float maxScroll = Math.max(0.0F, this.contentHeight - this.contentViewHeight);
         if (!(maxScroll <= 0.5F)) {
            boolean awake = System.nanoTime() - this.mainScrollActivityNanos < 900000000L;
            float act = this.anim("sb_main").update(awake ? 1.0F : 0.0F, 7.0F);
            if (!(act < 0.02F)) {
               float railX = x + w - 5.0F;
               float railY = y + 8.0F;
               float railH = h - 16.0F;
               renderer.rounded(railX, railY, 2.0F, railH, 1.0F, this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(255, 255, 255, 10), act)));
               float thumbH = Math.max(14.0F, railH * Math.min(1.0F, this.contentViewHeight / Math.max(this.contentHeight, 1.0F)));
               float travel = Math.min(1.0F, this.scroll / maxScroll);
               float velStretch = Motion.velocityStretch((this.scrollTarget - this.scroll) * 3.2F, 1.0, 6.0F);
               float thumbY = railY + travel * (railH - thumbH);
               renderer.rounded(
                  railX, thumbY - velStretch * 0.5F, 2.0F, thumbH + velStretch, 1.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 0.35F + 0.65F * act))
               );
            }
         }
      }
   }

   private int shortest(float[] values) {
      int result = 0;

      for (int i = 1; i < values.length; i++) {
         if (values[i] < values[result]) {
            result = i;
         }
      }

      return result;
   }

   private void drawGroup(
      Renderer2D renderer,
      String title,
      List<Module> modules,
      float x,
      float y,
      float w,
      float h,
      int mouseX,
      int mouseY,
      float groupAlpha,
      boolean showDivider
   ) {
      int mutedColor = ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, groupAlpha);
      String displayTitle = this.formatDivisionTitle(title);
      this.text(renderer, Fonts.MEDIUM, displayTitle, x + 4.0F, y + 10.0F, 10.0F, this.alpha(mutedColor));
      float cardY = y + 20.0F;
      float cardH = h - 20.0F;
      renderer.superellipseBlur(
         x,
         cardY,
         w,
         cardH,
         16.0F,
         Math.max(8.0F, ClientSettings.blurStrength() * 0.6F),
         this.alpha(ColorUtil.multiplyAlpha(ColorUtil.rgba(4, 4, 6, 128), groupAlpha))
      );
      float rowY = cardY + 4.0F;
      if (modules.isEmpty()) {
         this.text(renderer, Fonts.REGULAR, this.label("Empty", "Пусто"), x + 14.0F, rowY + 11.0F, 9.5F, mutedColor);
      } else {
         for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            boolean isLast = i == modules.size() - 1;
            this.drawModuleRow(renderer, module, x, rowY, w, mouseX, mouseY, groupAlpha, isLast);
            rowY += 33.0F;
         }
      }
   }

   private void drawModuleRow(Renderer2D renderer, Module module, float x, float y, float w, int mouseX, int mouseY, float groupAlpha, boolean isLast) {
      ClickGuiScreen.Rect rowRect = new ClickGuiScreen.Rect(x + 6.0F, y + 2.0F, w - 12.0F, 29.0F);
      float cy = y + 16.5F;
      float hover = this.anim("row:" + module.name()).spring(rowRect.contains(mouseX, mouseY) ? 1.0F : 0.0F, 320.0F, 26.0F);
      float press = this.impulseValue("press:row:" + module.name());
      float pressedCy = cy + press * 1.1F;
      if (hover > 0.01F) {
         renderer.superellipse(
            rowRect.x(),
            rowRect.y(),
            rowRect.w(),
            rowRect.h(),
            12.0F,
            this.alpha(ColorUtil.multiplyAlpha(ColorUtil.multiplyAlpha(Theme.ROW_HOVER, Easing.clamp01(hover)), groupAlpha))
         );
      }

      float flash = this.anim("flash:" + module.name()).update(0.0F, 5.0F);
      if (flash > 0.01F) {
         renderer.superellipse(
            rowRect.x(), rowRect.y(), rowRect.w(), rowRect.h(), 12.0F, this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(52.0F * flash * groupAlpha)))
         );
      }

      int nameColor = module.isEnabled() ? Theme.ACCENT : ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, Easing.clamp01(hover));
      this.text(
         renderer,
         Fonts.REGULAR,
         module.name(),
         x + 14.0F + Easing.clamp01(hover) * 2.2F,
         pressedCy,
         11.5F,
         this.alpha(ColorUtil.multiplyAlpha(nameColor, Math.max(0.35F, groupAlpha)))
      );
      float toggleX = x + w - 23.0F - 10.0F;
      float gearCx = toggleX - 19.0F;
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, rowRect, "module_row", module));
      float rightOffset = 71.0F;
      if (this.listeningModuleBind == module) {
         String label = "Press Key";
         float labelW = Fonts.REGULAR.width(label, 8.5F);
         this.text(renderer, Fonts.REGULAR, label, x + w - rightOffset - labelW - 4.0F, pressedCy, 8.5F, Theme.ACCENT);
      } else if (module.bind() != -1) {
         String label = module.bindLabel();
         float labelW = Fonts.REGULAR.width(label, 8.5F);
         this.text(
            renderer,
            Fonts.REGULAR,
            label,
            x + w - rightOffset - labelW - 4.0F,
            pressedCy,
            8.5F,
            this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, Math.max(0.35F, groupAlpha)))
         );
      }

      if (module.hasSettings()) {
         ClickGuiScreen.Rect gearRect = new ClickGuiScreen.Rect(gearCx - 9.0F, y, 18.0F, 33.0F);
         boolean gearHover = gearRect.contains(mouseX, mouseY);
         boolean gearActive = this.activeSettingsModule == module;
         float gearAnimValue = this.anim("gear:" + module.name()).update(!gearHover && !gearActive ? 0.0F : 1.0F, 14.0F);
         int gearColor = ColorUtil.lerp(ColorUtil.lerp(Theme.TEXT_MUTED, Theme.TEXT_PRIMARY, gearAnimValue), Theme.ACCENT, gearActive ? 1.0F : 0.0F);
         float glyphW = Fonts.VOLTAGE_ICONS.width("K", 9.5F);
         FontAlign.drawAtMid(
            Fonts.VOLTAGE_ICONS,
            renderer,
            "K",
            gearCx - glyphW * 0.5F + gearAnimValue * 1.0F,
            pressedCy,
            9.5F + gearAnimValue * 0.6F,
            this.alpha(ColorUtil.multiplyAlpha(gearColor, Math.max(0.45F, groupAlpha))),
            0.31F
         );
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, gearRect, "module_gear", module));
      }

      this.drawToggle(renderer, toggleX, pressedCy, module.isEnabled(), "module:" + module.name());
      float ripple = this.impulseValue("ripple:" + module.name());
      if (ripple > 0.02F && groupAlpha > 0.3F) {
         float ringT = 1.0F - ripple;
         float ringR = 7.0F + ringT * 19.0F;
         int ringColor = ColorUtil.multiplyAlpha(module.isEnabled() ? Theme.ACCENT : ColorUtil.rgba(200, 205, 215), Math.round(70.0F * ripple));
         renderer.ringArc(toggleX + 11.5F, pressedCy, ringR, 1.3F, 0.0F, 360.0F, this.alpha(ringColor));
         renderer.ringArc(toggleX + 11.5F, pressedCy, ringR * 0.62F, 1.0F, 0.0F, 360.0F, this.alpha(ColorUtil.multiplyAlpha(ringColor, 0.55F)));
      }

      if (!isLast) {
         renderer.rect(x + 10.0F, y + 33.0F - 1.0F, w - 20.0F, 1.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.DIVIDER, groupAlpha)));
      }
   }

   private float drawSettings(Renderer2D renderer, Module module, float x, float y, float w) {
      float current = y + 2.0F;
      String lastSection = "";

      for (Setting<?> setting : module.settings()) {
         if (setting.visible()) {
            if (!setting.section().isEmpty() && !setting.section().equals(lastSection)) {
               this.text(renderer, Fonts.MEDIUM, setting.section(), x + 14.0F, current + 12.0F, 8.0F, Theme.TEXT_MUTED);
               current += 18.0F;
               lastSection = setting.section();
            }

            current = this.drawSetting(renderer, setting, x + 10.0F, current, w - 20.0F, -999, -999);
         }
      }

      return current + 8.0F;
   }

   private float drawSetting(Renderer2D renderer, Setting<?> setting, float x, float y, float w, int mouseX, int mouseY) {
      if (setting instanceof SliderSetting slider) {
         float labelCy = y + 7.0F;
         float trackW = w - 14.0F;
         float trackX = x + 4.0F;
         String sliderId = Integer.toString(System.identityHashCode(slider));
         ClickGuiScreen.Rect grabZone = new ClickGuiScreen.Rect(trackX - 4.0F, y + 14.0F, trackW + 8.0F, 18.0F);
         String value = this.format(slider.get());
         float valueW = Fonts.REGULAR.width(value, 8.5F);
         float labelX = x + 4.0F;
         float valueX = x + w - valueW - 4.0F;
         float labelW = Math.max(0.0F, valueX - labelX - 6.0F);
         renderer.pushScissor(labelX, y, labelW, 16.0F);
         this.text(renderer, Fonts.REGULAR, this.clip(setting.name(), 9.5F, labelW), labelX, labelCy, 9.5F, Theme.TEXT_SECONDARY);
         renderer.popScissor();
         this.text(renderer, Fonts.REGULAR, value, valueX, labelCy, 8.5F, this.alpha(Theme.TEXT_PRIMARY));
         float fraction = Easing.clamp01((float)slider.fraction());
         boolean dragging = this.draggingSlider == slider;
         this.drawPillSlider(
            renderer,
            new ClickGuiScreen.Rect(trackX, y + 16.0F, trackW, 13.0F),
            fraction,
            "slider:" + sliderId,
            "slider_hov:" + sliderId,
            grabZone.contains(mouseX, mouseY),
            dragging
         );
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.SLIDER, grabZone, slider, null));
         return y + 34.0F;
      } else {
         float cy = y + 13.0F;
         if (!(setting instanceof ActionSetting)) {
            this.text(renderer, Fonts.REGULAR, setting.name(), x + 4.0F, cy, 9.5F, Theme.TEXT_SECONDARY);
         }

         if (setting instanceof BooleanSetting bool) {
            ClickGuiScreen.Rect toggleRect = new ClickGuiScreen.Rect(x + w - 23.0F - 4.0F, cy - 7.5F, 23.0F, 15.0F);
            this.drawToggle(renderer, toggleRect.x(), cy, bool.get(), "bool:" + System.identityHashCode(bool));
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.BOOL, new ClickGuiScreen.Rect(x, y, w, 26.0F), bool, null));
            return y + 26.0F;
         } else if (setting instanceof ModeSetting mode) {
            String value = mode.get();
            float textW = Fonts.REGULAR.width(value, 9.0F);
            float bw = Math.min(110.0F, Math.max(50.0F, textW + 18.0F));
            ClickGuiScreen.Rect rect = new ClickGuiScreen.Rect(x + w - bw - 4.0F, cy - 10.0F, bw, 20.0F);
            boolean hover = rect.contains(mouseX, mouseY);
            boolean isOpen = this.activeModeDropdown == mode;
            float hovAnim = this.anim("mode_btn:" + System.identityHashCode(mode)).update(!hover && !isOpen ? 0.0F : 1.0F, 14.0F);
            float modePress = this.impulseValue("press:MODE:" + System.identityHashCode(mode));
            ClickGuiScreen.Rect pressedRect = deflated(rect, modePress * 1.3F);
            int bg = this.alpha(
               ColorUtil.lerp(
                  ColorUtil.lerp(ColorUtil.rgba(255, 255, 255, 10), ColorUtil.rgba(255, 255, 255, 22), hovAnim), ColorUtil.rgba(0, 0, 0, 70), modePress
               )
            );
            renderer.rounded(pressedRect.x(), pressedRect.y(), pressedRect.w(), pressedRect.h(), 5.0F, bg);
            this.text(renderer, Fonts.REGULAR, this.clip(value, 9.0F, bw - 16.0F), pressedRect.x() + 6.0F, cy + modePress * 0.5F, 9.0F, Theme.TEXT_PRIMARY);
            float caretFlip = this.anim("caret_mode:" + System.identityHashCode(mode)).spring(isOpen ? 1.0F : 0.0F, 320.0F, 26.0F);
            this.drawTinyCaret(renderer, pressedRect.x() + pressedRect.w() - 7.0F, cy + modePress * 0.5F, Theme.TEXT_MUTED, Easing.clamp01(caretFlip));
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.MODE, rect, mode, rect));
            return y + 26.0F;
         } else if (setting instanceof MultiSetting multi) {
            float bw = Math.min(110.0F, Math.max(60.0F, Fonts.REGULAR.width(multi.preview(), 8.5F) + 20.0F));
            ClickGuiScreen.Rect rect = new ClickGuiScreen.Rect(x + w - bw - 4.0F, cy - 10.0F, bw, 20.0F);
            boolean hover = rect.contains(mouseX, mouseY);
            boolean isOpen = this.activeMultiDropdown == multi;
            float hovAnim = this.anim("multi_btn:" + System.identityHashCode(multi)).update(!hover && !isOpen ? 0.0F : 1.0F, 14.0F);
            float multiPress = this.impulseValue("press:MULTI:" + System.identityHashCode(multi));
            ClickGuiScreen.Rect pressedRect = deflated(rect, multiPress * 1.3F);
            int bg = this.alpha(
               ColorUtil.lerp(
                  ColorUtil.lerp(ColorUtil.rgba(255, 255, 255, 10), ColorUtil.rgba(255, 255, 255, 22), hovAnim), ColorUtil.rgba(0, 0, 0, 70), multiPress
               )
            );
            renderer.rounded(pressedRect.x(), pressedRect.y(), pressedRect.w(), pressedRect.h(), 5.0F, bg);
            this.text(
               renderer, Fonts.REGULAR, this.clip(multi.preview(), 8.5F, bw - 16.0F), pressedRect.x() + 6.0F, cy + multiPress * 0.5F, 8.5F, Theme.TEXT_PRIMARY
            );
            float caretFlip = this.anim("caret_multi:" + System.identityHashCode(multi)).spring(isOpen ? 1.0F : 0.0F, 320.0F, 26.0F);
            this.drawTinyCaret(renderer, pressedRect.x() + pressedRect.w() - 7.0F, cy + multiPress * 0.5F, Theme.TEXT_MUTED, Easing.clamp01(caretFlip));
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.MULTI, rect, multi, rect));
            return y + 26.0F;
         } else if (setting instanceof ColorSetting color) {
            ClickGuiScreen.Rect rect = new ClickGuiScreen.Rect(x + w - 28.0F, cy - 9.0F, 24.0F, 18.0F);
            boolean hover = rect.contains(mouseX, mouseY);
            float hovAnim = this.anim("color_btn:" + System.identityHashCode(color)).update(!hover && this.activeColorPicker != color ? 0.0F : 1.0F, 14.0F);
            float grow = Easing.clamp01(hovAnim) * 1.5F;
            renderer.rounded(
               rect.x() - grow * 0.5F,
               rect.y() - grow * 0.5F,
               rect.w() + grow,
               rect.h() + grow,
               5.0F,
               this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(16.0F + 14.0F * hovAnim)))
            );
            renderer.rounded(
               rect.x() + 2.0F - grow * 0.25F,
               rect.y() + 2.0F - grow * 0.35F,
               rect.w() - 4.0F + grow * 0.5F,
               rect.h() - 4.0F + grow * 0.5F,
               4.0F,
               this.alpha(color.get())
            );
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.COLOR, rect, color, null));
            return y + 26.0F;
         } else if (setting instanceof ActionSetting action) {
            float bw = Math.min(112.0F, Math.max(76.0F, Fonts.REGULAR.width(action.name(), 8.5F) + 22.0F));
            ClickGuiScreen.Rect rect = new ClickGuiScreen.Rect(x + w - bw - 4.0F, cy - 10.0F, bw, 20.0F);
            boolean hover = rect.contains(mouseX, mouseY);
            float actionHover = this.anim("action_btn:" + System.identityHashCode(action)).update(hover ? 1.0F : 0.0F, 15.0F);
            float actionPress = this.impulseValue("press:action:" + System.identityHashCode(action));
            ClickGuiScreen.Rect pressedRect = deflated(rect, actionPress * 1.4F);
            renderer.rounded(
               pressedRect.x(),
               pressedRect.y(),
               pressedRect.w(),
               pressedRect.h(),
               6.0F,
               this.alpha(ColorUtil.lerp(ColorUtil.lerp(Theme.FIELD, Theme.ACCENT_SOFT_STRONG, actionHover), ColorUtil.rgba(255, 255, 255, 26), actionPress))
            );
            float tw = Fonts.REGULAR.width(action.name(), 8.5F);
            this.text(
               renderer,
               !(actionHover > 0.4F) && !(actionPress > 0.4F) ? Fonts.REGULAR : Fonts.MEDIUM,
               action.name(),
               pressedRect.x() + (pressedRect.w() - tw) * 0.5F,
               cy + actionPress * 0.6F,
               8.5F,
               this.alpha(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.ACCENT, Math.max(actionHover, actionPress)))
            );
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, rect, "action_setting", action));
            return y + 26.0F;
         } else if (setting instanceof TextSetting textSetting) {
            String val = textSetting.get();
            float bw = Math.max(80.0F, Fonts.REGULAR.width(val, 8.5F) + 18.0F);
            bw = Math.min(w - 100.0F, bw);
            ClickGuiScreen.Rect rect = new ClickGuiScreen.Rect(x + w - bw - 4.0F, cy - 10.0F, bw, 20.0F);
            boolean hover = rect.contains(mouseX, mouseY);
            boolean focused = this.listeningText == textSetting;
            float focus = Easing.clamp01(this.anim("text_focus:" + System.identityHashCode(textSetting)).spring(focused ? 1.0F : 0.0F, 320.0F, 26.0F));
            int border = ColorUtil.lerp(hover ? Theme.CHIP_BORDER : Theme.FIELD_BORDER, Theme.ACCENT, focus);
            int bg = Theme.FIELD;
            int textClr = !focused && !hover ? Theme.TEXT_SECONDARY : Theme.TEXT_PRIMARY;
            renderer.rounded(rect.x(), rect.y(), rect.w(), rect.h(), 5.0F, this.alpha(border));
            renderer.rounded(rect.x() + 1.0F, rect.y() + 1.0F, rect.w() - 2.0F, rect.h() - 2.0F, 4.0F, this.alpha(bg));
            renderer.pushScissor(rect.x() + 4.0F, rect.y(), rect.w() - 8.0F, rect.h());
            float tw = Fonts.REGULAR.width(val, 8.5F);
            float tx = tw > rect.w() - 10.0F ? rect.x() + rect.w() - 6.0F - tw : rect.x() + 6.0F;
            this.text(renderer, Fonts.REGULAR, val, tx, cy, 8.5F, textClr);
            if (focus > 0.03F) {
               float caretAlpha = 110.0F + 120.0F * (float)Math.sin(System.currentTimeMillis() * 0.006) * focus;
               renderer.rect(tx + tw + 1.5F, cy - 5.0F, 1.1F, 10.0F, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, Math.round(Math.max(30.0F, caretAlpha)))));
            }

            renderer.popScissor();
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, rect, "text_setting:" + setting.name(), textSetting));
            return y + 26.0F;
         } else {
            if (setting instanceof BindSetting bind) {
               boolean listening = bind.listening();
               float bw = listening ? 48.0F : Math.max(58.0F, Fonts.REGULAR.width(bind.label(), 8.5F) + 18.0F);
               ClickGuiScreen.Rect rect = new ClickGuiScreen.Rect(x + w - bw - 4.0F, cy - 10.0F, bw, 20.0F);
               float hovAnim = this.anim("bind:" + System.identityHashCode(bind)).update(!rect.contains(mouseX, mouseY) && !listening ? 0.0F : 1.0F, 14.0F);
               renderer.rounded(
                  rect.x(),
                  rect.y(),
                  rect.w(),
                  rect.h(),
                  7.0F,
                  this.alpha(ColorUtil.lerp(ColorUtil.rgba(255, 255, 255, 10), ColorUtil.rgba(255, 255, 255, 24), hovAnim))
               );
               if (listening) {
                  long t = System.currentTimeMillis();

                  for (int i = 0; i < 3; i++) {
                     float wave = 0.5F + 0.5F * (float)Math.sin(t * 0.006 - i * 0.9);
                     renderer.circle(
                        rect.x() + rect.w() * 0.5F + (i - 1) * 7.0F, cy, 1.8F, this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(80.0F + 150.0F * wave)))
                     );
                  }
               } else {
                  this.text(
                     renderer,
                     Fonts.REGULAR,
                     bind.label(),
                     rect.x() + 9.0F,
                     cy,
                     8.5F,
                     this.alpha(ColorUtil.lerp(Theme.TEXT_SECONDARY, Theme.TEXT_PRIMARY, hovAnim))
                  );
               }

               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.BIND, rect, bind, null));
            }

            return y + 26.0F;
         }
      }
   }

   private void drawModeDropdownPopover(Renderer2D renderer, ModeSetting mode, ClickGuiScreen.Rect anchor, int mouseX, int mouseY) {
      if (mode != null && anchor != null) {
         float rawOpen = this.anim("mode_popover:" + System.identityHashCode(mode)).update(1.0F, 18.0F);
         float openAnim = Easing.outExpo(rawOpen);
         float maxOptW = 0.0F;

         for (String opt : mode.modes()) {
            maxOptW = Math.max(maxOptW, Fonts.REGULAR.width(opt, 9.0F));
         }

         float popW = Math.max(105.0F, maxOptW + 36.0F);
         float popH = (mode.modes().size() * 22.0F + 8.0F) * openAnim;
         if (!(popH < 2.0F)) {
            float popX = anchor.x() + anchor.w() + 6.0F;
            float scaledW = this.width / SCALE;
            if (popX + popW > scaledW - 8.0F) {
               popX = anchor.x() - popW - 6.0F;
            }

            float popY = Math.max(8.0F, Math.min(this.height / SCALE - popH - 8.0F, anchor.y() - 2.0F));
            renderer.shadow(popX, popY, popW, popH, 12.0F, 14.0F, this.alpha(ColorUtil.rgba(0, 0, 0, 140), openAnim));
            renderer.overlayBlurRect(popX, popY, popW, popH, 12.0F, 16.0F, this.alpha(ColorUtil.rgba(18, 20, 26, 248), openAnim));
            renderer.roundedOutline(popX, popY, popW, popH, 12.0F, 1.0F, this.alpha(ColorUtil.rgba(255, 255, 255, 12), openAnim));
            renderer.pushScissor(popX, popY, popW, popH);
            int selectedIndex = Math.max(0, mode.modes().indexOf(mode.get()));
            String popoverId = Integer.toString(System.identityHashCode(mode));
            float indicatorSpring = this.anim("mode_selbar:" + popoverId).spring(selectedIndex * 22.0F, 185.0F, 19.0F);

            for (int i = 0; i < mode.modes().size(); i++) {
               String option = mode.modes().get(i);
               float itemReveal = Easing.outCubic(Motion.revealIndexed(rawOpen, i, Math.max(mode.modes().size(), 1), 0.45F));
               if (!(itemReveal < 0.01F)) {
                  float itemY = popY + 4.0F + i * 22.0F + (1.0F - itemReveal) * 8.0F;
                  ClickGuiScreen.Rect itemRect = new ClickGuiScreen.Rect(popX + 4.0F, itemY, popW - 8.0F, 20.0F);
                  boolean isSelected = option.equals(mode.get());
                  boolean hover = itemRect.contains(mouseX, mouseY);
                  float hoverAnim = this.anim("mode_opt:" + option).spring(hover && !isSelected ? 1.0F : 0.0F, 320.0F, 26.0F);
                  float optPress = this.impulseValue("press:MODE_OPTION:" + popoverId + ":" + option);
                  float itemFade = openAnim * itemReveal;
                  if (isSelected) {
                     renderer.rounded(
                        itemRect.x(),
                        itemRect.y(),
                        itemRect.w(),
                        itemRect.h(),
                        6.0F,
                        this.alpha(
                           ColorUtil.multiplyAlpha(ColorUtil.lerp(ColorUtil.rgba(255, 255, 255, 16), ColorUtil.rgba(255, 255, 255, 40), optPress), itemFade)
                        )
                     );
                     this.text(renderer, Fonts.MEDIUM, option, itemRect.x() + 10.0F, itemY + 10.0F + optPress * 0.5F, 9.0F, this.alpha(-1, itemFade));
                  } else {
                     if (Math.max(hoverAnim, optPress) > 0.01F) {
                        renderer.rounded(
                           itemRect.x(),
                           itemRect.y(),
                           itemRect.w(),
                           itemRect.h(),
                           6.0F,
                           this.alpha(
                              ColorUtil.rgba(255, 255, 255, Math.round((12.0F + 18.0F * optPress) * Math.max(Easing.clamp01(hoverAnim), optPress))), itemFade
                           )
                        );
                     }

                     int optColor = ColorUtil.lerp(ColorUtil.lerp(ColorUtil.rgba(200, 200, 205, 160), -1, Easing.clamp01(hoverAnim)), -1, optPress);
                     this.text(renderer, Fonts.REGULAR, option, itemRect.x() + 10.0F, itemY + 10.0F + optPress * 0.5F, 9.0F, this.alpha(optColor, itemFade));
                  }

                  this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.MODE_OPTION, itemRect, mode, option));
               }
            }

            float railReveal = Easing.outCubic(Motion.reveal(rawOpen, 0.25F, 0.4F));
            if (railReveal > 0.02F) {
               renderer.rounded(popX + 1.5F, popY + 7.0F + indicatorSpring, 2.2F, 14.0F, 1.1F, this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, railReveal)));
            }

            renderer.popScissor();
         }
      }
   }

   private void drawMultiDropdownPopover(Renderer2D renderer, MultiSetting multi, ClickGuiScreen.Rect anchor, int mouseX, int mouseY) {
      if (multi != null && anchor != null) {
         float rawOpen = this.anim("multi_popover:" + System.identityHashCode(multi)).update(1.0F, 18.0F);
         float openAnim = Easing.outExpo(rawOpen);
         float maxOptW = 0.0F;

         for (String opt : multi.options()) {
            maxOptW = Math.max(maxOptW, Fonts.REGULAR.width(opt, 9.0F));
         }

         float popW = Math.max(105.0F, maxOptW + 36.0F);
         float popH = (multi.total() * 22.0F + 8.0F) * openAnim;
         if (!(popH < 2.0F)) {
            float popX = anchor.x() + anchor.w() + 6.0F;
            float scaledW = this.width / SCALE;
            if (popX + popW > scaledW - 8.0F) {
               popX = anchor.x() - popW - 6.0F;
            }

            float popY = Math.max(8.0F, Math.min(this.height / SCALE - popH - 8.0F, anchor.y() - 2.0F));
            renderer.shadow(popX, popY, popW, popH, 12.0F, 14.0F, this.alpha(ColorUtil.rgba(0, 0, 0, 140), openAnim));
            renderer.overlayBlurRect(popX, popY, popW, popH, 12.0F, 16.0F, this.alpha(ColorUtil.rgba(18, 20, 26, 248), openAnim));
            renderer.roundedOutline(popX, popY, popW, popH, 12.0F, 1.0F, this.alpha(ColorUtil.rgba(255, 255, 255, 12), openAnim));
            renderer.pushScissor(popX, popY, popW, popH);

            for (int i = 0; i < multi.options().size(); i++) {
               String option = multi.options().get(i);
               float itemReveal = Easing.outCubic(Motion.revealIndexed(rawOpen, i, Math.max(multi.total(), 1), 0.45F));
               if (!(itemReveal < 0.01F)) {
                  float itemY = popY + 4.0F + i * 22.0F + (1.0F - itemReveal) * 8.0F;
                  ClickGuiScreen.Rect itemRect = new ClickGuiScreen.Rect(popX + 4.0F, itemY, popW - 8.0F, 20.0F);
                  boolean isSelected = multi.isSelected(option);
                  boolean hover = itemRect.contains(mouseX, mouseY);
                  String optionId = Integer.toString(System.identityHashCode(multi)) + ":" + option;
                  float hoverAnim = this.anim("multi_opt:" + optionId).spring(hover && !isSelected ? 1.0F : 0.0F, 320.0F, 26.0F);
                  float optPress = this.impulseValue("press:MULTI_OPTION:" + optionId);
                  float checked = Easing.clamp01(this.anim("multi_chk:" + optionId).spring(isSelected ? 1.0F : 0.0F, 320.0F, 26.0F));
                  float rowFade = openAnim * itemReveal;
                  if (checked > 0.01F) {
                     int selBg = ColorUtil.lerp(ColorUtil.rgba(255, 255, 255, 16), ColorUtil.rgba(255, 255, 255, 40), optPress);
                     renderer.rounded(
                        itemRect.x(), itemRect.y(), itemRect.w(), itemRect.h(), 6.0F, this.alpha(ColorUtil.multiplyAlpha(selBg, checked), rowFade)
                     );
                  }

                  if (hoverAnim > 0.01F && checked < 0.99F) {
                     renderer.rounded(
                        itemRect.x(),
                        itemRect.y(),
                        itemRect.w(),
                        itemRect.h(),
                        6.0F,
                        this.alpha(
                           ColorUtil.rgba(255, 255, 255, Math.round((12.0F + 18.0F * optPress) * Math.max(Easing.clamp01(hoverAnim), optPress))),
                           rowFade * (1.0F - checked)
                        )
                     );
                  }

                  int unselectedColor = ColorUtil.lerp(ColorUtil.lerp(ColorUtil.rgba(200, 200, 205, 160), -1, Easing.clamp01(hoverAnim)), -1, optPress);
                  int textColor = ColorUtil.lerp(unselectedColor, -1, checked);
                  this.text(
                     renderer,
                     isSelected ? Fonts.MEDIUM : Fonts.REGULAR,
                     option,
                     itemRect.x() + 10.0F,
                     itemY + 10.0F + optPress * 0.5F,
                     9.0F,
                     this.alpha(textColor, rowFade)
                  );
                  this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.MULTI_OPTION, itemRect, multi, option));
               }
            }

            renderer.popScissor();
         }
      }
   }

   private void drawColorPickerPopup(Renderer2D renderer, ColorSetting setting, float x, float y, int mouseX, int mouseY) {
      this.drawColorPickerPopup(renderer, setting, x, y, mouseX, mouseY, 1.0F, true);
   }

   private void drawColorPickerPopup(Renderer2D renderer, ColorSetting setting, float x, float y, int mouseX, int mouseY, float openTarget, boolean interactive) {
      float rawOpen = this.anim("color_picker_open").update(openTarget, 14.0F);
      float open = Easing.outExpo(rawOpen);
      float unfold = Easing.outCubic(Motion.reveal(rawOpen, 0.08F, 0.6F));
      float popupW = 158.0F;
      float popupH = 177.0F;
      float popupWv = 158.0F * (0.9F + 0.1F * unfold);
      float popupHv = 177.0F * (0.3F + 0.7F * unfold);
      float py = y - (1.0F - open) * 7.0F;
      float dy = py - y;
      float svX = x + 10.0F;
      float svY = y + 36.0F + dy;
      float svW = 108.0F;
      float svH = 110.0F;
      float hueX = x + 123.0F;
      float railW = 9.0F;
      float alphaX = x + 139.0F;
      float sat = Easing.clamp01(this.anim("color_picker_sat:" + System.identityHashCode(setting)).spring(setting.saturation(), 320.0F, 26.0F));
      float brightness = Easing.clamp01(this.anim("color_picker_bri:" + System.identityHashCode(setting)).spring(setting.brightness(), 320.0F, 26.0F));
      float hueValue = Easing.clamp01(this.anim("color_picker_hue:" + System.identityHashCode(setting)).spring(setting.hue(), 320.0F, 26.0F));
      float opacityValue = Easing.clamp01(this.anim("color_picker_alpha:" + System.identityHashCode(setting)).spring(setting.alpha(), 320.0F, 26.0F));
      renderer.shadow(x, py, popupWv, popupHv, 11.0F, 12.0F, this.alpha(ColorUtil.rgba(0, 0, 0, 115), open));
      renderer.overlayBlurRect(x, py, popupWv, popupHv, 11.0F, 14.0F, this.alpha(ColorUtil.rgba(10, 12, 16, 142), open));
      renderer.pushScissor(x, py, popupWv, popupHv);
      renderer.gradient(
         x + 1.0F,
         py + 1.0F,
         156.0F,
         42.0F,
         10.0F,
         this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 0.12F), open),
         this.alpha(ColorUtil.multiplyAlpha(Theme.ACCENT, 0.06F), open),
         this.alpha(0, open),
         this.alpha(0, open)
      );
      renderer.rounded(x + 0.7F, py + 0.7F, 156.6F, 175.6F, 10.3F, this.alpha(ColorUtil.rgba(255, 255, 255, 16), open));
      this.text(renderer, Fonts.MEDIUM, this.label("Color picker", "Выбор цвета"), x + 10.0F, py + 13.0F, 9.0F, this.alpha(Theme.TEXT_PRIMARY, open));
      this.text(
         renderer,
         Fonts.REGULAR,
         this.label("Choose a color for the element", "Выберите цвет для элемента"),
         x + 10.0F,
         py + 25.0F,
         6.5F,
         this.alpha(Theme.TEXT_MUTED, open)
      );
      int pureHue = ColorUtil.hsb(setting.hue(), 1.0F, 1.0F);
      renderer.shadow(svX, svY, 108.0F, 110.0F, 4.0F, 4.0F, this.alpha(ColorUtil.rgba(0, 0, 0, 80), open));
      renderer.horizontalGradient(svX, svY, 108.0F, 110.0F, 4.0F, this.alpha(-1, open), this.alpha(pureHue, open));
      renderer.gradient(svX, svY, 108.0F, 110.0F, 4.0F, this.alpha(0, open), this.alpha(0, open), this.alpha(-16777216, open), this.alpha(-16777216, open));
      int[] hueStops = new int[]{-65536, -256, -16711936, -16711681, -16776961, -65281, -65536};
      float segment = 18.333334F;

      for (int i = 0; i < 6; i++) {
         renderer.gradient(
            hueX,
            svY + i * segment,
            9.0F,
            segment + 0.5F,
            i != 0 && i != 5 ? 0.0F : 2.0F,
            this.alpha(hueStops[i], open),
            this.alpha(hueStops[i], open),
            this.alpha(hueStops[i + 1], open),
            this.alpha(hueStops[i + 1], open)
         );
      }

      int rgb = ColorUtil.withAlpha(setting.get(), 255);
      renderer.gradient(alphaX, svY, 9.0F, 110.0F, 2.0F, this.alpha(rgb, open), this.alpha(rgb, open), this.alpha(-16448251, open), this.alpha(-16448251, open));
      float markerX = svX + sat * 108.0F;
      float markerY = svY + (1.0F - brightness) * 110.0F;
      float markerPulse = 0.5F + 0.5F * (float)Math.sin(System.nanoTime() * 3.5E-9);
      boolean svDragging = this.draggingColor == setting && this.draggingColorMode == 1;
      float markerGlow = ClientSettings.fpsBoost() ? 0.0F : Math.max(markerPulse * 0.35F, svDragging ? 0.65F : 0.0F);
      if (markerGlow > 0.03F) {
         renderer.ringArc(markerX, markerY, 7.5F, 1.2F, 0.0F, 360.0F, this.alpha(ColorUtil.multiplyAlpha(rgb, Math.round(110.0F * markerGlow)), open));
      }

      renderer.shadow(
         markerX - 3.0F - markerGlow * 1.5F,
         markerY - 3.0F - markerGlow * 1.5F,
         6.0F + markerGlow * 3.0F,
         6.0F + markerGlow * 3.0F,
         3.0F,
         3.0F,
         this.alpha(ColorUtil.rgba(0, 0, 0, 100), open)
      );
      renderer.rounded(
         markerX - 3.0F - markerGlow * 1.5F, markerY - 3.0F - markerGlow * 1.5F, 6.0F + markerGlow * 3.0F, 6.0F + markerGlow * 3.0F, 3.0F, this.alpha(-1, open)
      );
      renderer.rounded(markerX - 1.7F, markerY - 1.7F, 3.4F, 3.4F, 1.7F, this.alpha(rgb, open));
      float hueY = svY + hueValue * 110.0F;
      renderer.rounded(hueX - 1.0F, hueY - 1.5F, 11.0F, 3.0F, 1.0F, this.alpha(-1, open));
      float alphaY = svY + (1.0F - opacityValue) * 110.0F;
      renderer.rounded(alphaX - 1.0F, alphaY - 1.5F, 11.0F, 3.0F, 1.0F, this.alpha(-1, open));
      ClickGuiScreen.Rect sv = new ClickGuiScreen.Rect(svX, svY, 108.0F, 110.0F);
      ClickGuiScreen.Rect hue = new ClickGuiScreen.Rect(hueX, svY, 9.0F, 110.0F);
      ClickGuiScreen.Rect opacity = new ClickGuiScreen.Rect(alphaX, svY, 9.0F, 110.0F);
      if (interactive) {
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.COLOR_SV, sv, setting, null));
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.COLOR_HUE, hue, setting, null));
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.COLOR_ALPHA, opacity, setting, null));
      }

      float rowY = py + 153.0F;
      float hexReveal = Easing.outCubic(Motion.reveal(rawOpen, 0.45F, 0.4F));
      ClickGuiScreen.Rect hex = new ClickGuiScreen.Rect(x + 10.0F + (1.0F - hexReveal) * 10.0F, rowY, 138.0F, 16.0F);
      renderer.rounded(hex.x(), hex.y(), hex.w(), hex.h(), 4.0F, this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(10.0F * hexReveal)), open));
      String hexValue = String.format(
         "#%02X%02X%02X%02X", setting.get() >> 16 & 0xFF, setting.get() >> 8 & 0xFF, setting.get() & 0xFF, setting.get() >>> 24 & 0xFF
      );
      this.centeredText(renderer, Fonts.REGULAR, hexValue, hex, 6.5F, this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_SECONDARY, hexReveal), open));
      renderer.popScissor();
   }

   private List<Module> modulesToShow() {
      boolean dev = ClientSettings.developerMode();
      if (this.search.isBlank()) {
         List<Module> list = ClientCore.INSTANCE.modules().byCategory(this.selected);
         if (dev) {
            return list;
         }

         List<Module> filtered = new ArrayList<>();
         for (Module module : list) {
            if (!module.isDeveloperOnly()) {
               filtered.add(module);
            }
         }

         return filtered;
      }

      String query = this.search.toLowerCase(Locale.ROOT);
      List<Module> result = new ArrayList<>();

      for (Module module : ClientCore.INSTANCE.modules().modules()) {
         if (!dev && module.isDeveloperOnly()) {
            continue;
         }

         if (module.name().toLowerCase(Locale.ROOT).contains(query) || module.group().toLowerCase(Locale.ROOT).contains(query)) {
            result.add(module);
         }
      }

      return result;
   }

   private float groupHeight(String title, List<Module> modules) {
      float height = 28.0F;
      if (modules.isEmpty()) {
         height += 22.0F;
      }

      for (Module module : modules) {
         height += 33.0F;
      }

      return height;
   }

   private String normalizeDivisionKey(String group) {
      if (group != null && !group.isBlank()) {
         String g = group.trim();
         if (g.equalsIgnoreCase("Бой") || g.equalsIgnoreCase("Combat") || g.equalsIgnoreCase("Aura")) {
            return "Combat";
         } else if (g.equalsIgnoreCase("Утилиты") || g.equalsIgnoreCase("Utilities") || g.equalsIgnoreCase("Tweaks")) {
            return "Utilities";
         } else if (g.equalsIgnoreCase("Движение") || g.equalsIgnoreCase("Movement")) {
            return "Movement";
         } else if (g.equalsIgnoreCase("Мир") || g.equalsIgnoreCase("World")) {
            return "World";
         } else if (g.equalsIgnoreCase("Эффекты") || g.equalsIgnoreCase("Effects")) {
            return "Effects";
         } else if (g.equalsIgnoreCase("Декор") || g.equalsIgnoreCase("Decor")) {
            return "Decor";
         } else if (g.equalsIgnoreCase("Камера") || g.equalsIgnoreCase("Camera")) {
            return "Camera";
         } else if (g.equalsIgnoreCase("Подсветка") || g.equalsIgnoreCase("ESP")) {
            return "ESP";
         } else if (g.equalsIgnoreCase("Геймплей") || g.equalsIgnoreCase("Gameplay")) {
            return "Gameplay";
         } else if (g.equalsIgnoreCase("Интерфейс") || g.equalsIgnoreCase("Interface")) {
            return "Interface";
         } else if (g.equalsIgnoreCase("Игрок") || g.equalsIgnoreCase("Player")) {
            return "Player";
         } else if (g.equalsIgnoreCase("Инвентарь") || g.equalsIgnoreCase("Inventory")) {
            return "Inventory";
         } else {
            return !g.equalsIgnoreCase("Управление") && !g.equalsIgnoreCase("Management") ? g : "Management";
         }
      } else {
         return "Main";
      }
   }

   private String formatDivisionTitle(String key) {
      if (key != null && !key.isBlank()) {
         String k = this.normalizeDivisionKey(key);
         boolean ru = ClientSettings.language() == ClientSettings.Language.RUSSIAN;

         return switch (k) {
            case "Combat" -> ru ? "Бой" : "Combat";
            case "Utilities" -> ru ? "Утилиты" : "Utilities";
            case "Movement" -> ru ? "Движение" : "Movement";
            case "World" -> ru ? "Мир" : "World";
            case "Effects" -> ru ? "Эффекты" : "Effects";
            case "Decor" -> ru ? "Декор" : "Decor";
            case "Camera" -> ru ? "Камера" : "Camera";
            case "ESP" -> ru ? "Подсветка" : "ESP";
            case "Gameplay" -> ru ? "Геймплей" : "Gameplay";
            case "Interface" -> ru ? "Интерфейс" : "Interface";
            case "Player" -> ru ? "Игрок" : "Player";
            case "Inventory" -> ru ? "Инвентарь" : "Inventory";
            case "Management" -> ru ? "Управление" : "Management";
            default -> key;
         };
      } else {
         return "";
      }
   }

   private float settingsHeight(Module module) {
      float height = 2.0F;
      String lastSection = "";

      for (Setting<?> setting : module.settings()) {
         if (setting.visible()) {
            if (!setting.section().isEmpty() && !setting.section().equals(lastSection)) {
               height += 18.0F;
               lastSection = setting.section();
            }

            if (setting instanceof SliderSetting) {
               height += 34.0F;
            } else if (setting instanceof ModeSetting mode) {
               height += 26.0F + (this.expandedModes.contains(mode) ? 20.0F * mode.modes().size() + 4.0F : 0.0F);
            } else if (setting instanceof MultiSetting multi) {
               height += 26.0F + (this.expandedMultis.contains(multi) ? 20.0F * multi.total() + 4.0F : 0.0F);
            } else if (setting instanceof ColorSetting color) {
               float progress = this.anim("color:" + System.identityHashCode(color)).value();
               height += 26.0F;
               if (progress > 0.01F) {
                  height += 48.0F * progress;
               }
            } else {
               height += 26.0F;
            }
         }
      }

      return height;
   }

   private void drawDoubleArrow(Renderer2D renderer, float x, float centerY, int color) {
      float cyUp = centerY - 3.0F;
      renderer.rounded(x + 2.5F, cyUp - 2.0F, 1.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 1.5F, cyUp - 1.0F, 3.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 0.5F, cyUp, 5.0F, 1.0F, 0.5F, color);
      renderer.rounded(x, cyUp + 1.0F, 6.0F, 1.0F, 0.5F, color);
      float cyDown = centerY + 3.0F;
      renderer.rounded(x, cyDown - 1.0F, 6.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 0.5F, cyDown, 5.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 1.5F, cyDown + 1.0F, 3.0F, 1.0F, 0.5F, color);
      renderer.rounded(x + 2.5F, cyDown + 2.0F, 1.0F, 1.0F, 0.5F, color);
   }

   private void drawAccountsIcon(Renderer2D renderer, float x, float centerY, int color) {
      this.text(renderer, Fonts.PRISMA_ICON, "D", x - 1.0F, centerY, 13.0F, color);
   }

   private void drawTrashBin(Renderer2D renderer, float x, float centerY, int color) {
      this.text(renderer, Fonts.PRISMA_ICON, "A", x, centerY, 10.0F, color);
   }

   private void drawPlayIcon(Renderer2D renderer, float x, float centerY, int color) {
      this.text(renderer, Fonts.PRISMA_ICON, "C", x, centerY, 9.0F, color);
   }

   private void drawConfigsIcon(Renderer2D renderer, float x, float centerY, int color) {
      float iconSize = 16.0F;
      Fonts.ICON.draw(renderer, "h", x, FontAlign.top(Fonts.ICON, iconSize, centerY, 0.44F), iconSize, color);
   }

   private void drawConfigsManager(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float appear) {
      float winAlpha = appear;
      this.contentViewHeight = h - 42.0F - 14.0F;
      float ctrlY = y + 12.0F;
      ClickGuiScreen.Rect addBtn = new ClickGuiScreen.Rect(x + 16.0F, ctrlY, 76.0F, 22.0F);
      this.drawManagerButton(renderer, addBtn, "+ Новый", "press:addcfg", mouseX, mouseY, true, 1.0F);
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, addBtn, "add_config", null));
      ClickGuiScreen.Rect dirBtn = new ClickGuiScreen.Rect(x + 16.0F + 76.0F + 8.0F, ctrlY, 30.0F, 22.0F);
      boolean dirHover = dirBtn.contains(mouseX, mouseY);
      float dirPress = this.impulseValue("press:dirbtn");
      ClickGuiScreen.Rect dirPressed = deflated(dirBtn, dirPress * 1.4F);
      int dirBg = this.alpha(ColorUtil.lerp(Theme.FIELD, Theme.ACCENT_SOFT_STRONG, Math.max(dirHover ? 1.0F : 0.0F, dirPress * 0.8F)));
      renderer.rounded(dirPressed.x(), dirPressed.y(), dirPressed.w(), dirPressed.h(), 5.0F, this.alpha(Theme.CARD_BORDER));
      renderer.rounded(dirPressed.x() + 1.0F, dirPressed.y() + 1.0F, dirPressed.w() - 2.0F, dirPressed.h() - 2.0F, 4.0F, dirBg);
      int dirColor = ColorUtil.lerp(dirHover ? Theme.ACCENT : Theme.TEXT_SECONDARY, Theme.ACCENT, dirPress);
      float dirIconSize = 13.0F;
      float dirMidY = dirPressed.y() + dirPressed.h() * 0.5F + dirPress * 0.5F;
      Fonts.ICON
         .draw(
            renderer,
            "h",
            dirPressed.x() + 15.0F - Fonts.ICON.width("h", dirIconSize) * 0.5F,
            FontAlign.top(Fonts.ICON, dirIconSize, dirMidY, 0.44F),
            dirIconSize,
            dirColor
         );
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, dirBtn, "configs_dir", null));
      float listY = y + 42.0F;
      float listH = h - 42.0F - 14.0F;
      float listScissorH = listH - 8.0F;
      boolean listScissor = w > 0.5F && listScissorH > 0.5F;
      if (listScissor) {
         renderer.pushScissor(x, listY, w, listScissorH);
      }

      List<ConfigStorage.Config> list = ClientCore.INSTANCE.configStorage().listConfigs();
      if (!this.search.isBlank()) {
         String query = this.search.toLowerCase(Locale.ROOT);
         list = list.stream().filter(c -> c.name().toLowerCase(Locale.ROOT).contains(query)).toList();
      }

      float rowW = w - 28.0F;
      float rowX = x + 14.0F;
      float currentY = listY + 2.0F - this.scroll;

      for (int i = 0; i < list.size(); i++) {
         ConfigStorage.Config cfg = list.get(i);
         float rowY = currentY;
         float rowH = 44.0F;
         if (rowY + rowH >= listY && rowY <= listY + listH) {
            float rowReveal = Easing.outCubic(Motion.revealIndexed(winAlpha, i, 8, 0.45F));
            float rowDrop = (1.0F - rowReveal) * 9.0F;
            float rowDrawY = rowY + rowDrop;
            boolean active = cfg.name().equalsIgnoreCase(ClientCore.INSTANCE.configStorage().getActiveConfig());
            String rowKey = "cfgrow:" + cfg.name();
            boolean rowHovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowDrawY && mouseY <= rowDrawY + rowH;
            float rowHover = this.anim(rowKey).spring(rowHovered ? 1.0F : 0.0F, 320.0F, 26.0F);
            int bg = this.alpha(ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, Easing.clamp01(rowHover)));
            if (rowReveal < 0.98F) {
               bg = this.alpha(ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, Easing.clamp01(rowHover)), rowReveal));
            }

            renderer.rounded(rowX, rowDrawY, rowW, rowH, 8.0F, bg);
            if (Easing.clamp01(rowHover) > 0.02F) {
               renderer.roundedOutline(
                  rowX, rowDrawY, rowW, rowH, 8.0F, 1.0F, this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(22.0F * Easing.clamp01(rowHover) * rowReveal)))
               );
            }

            int nameColor = active ? Theme.ACCENT : Theme.TEXT_PRIMARY;
            this.text(renderer, Fonts.MEDIUM, cfg.name(), rowX + 16.0F, rowDrawY + 15.0F, 11.0F, this.alpha(ColorUtil.multiplyAlpha(nameColor, rowReveal)));
            this.text(
               renderer,
               Fonts.REGULAR,
               "Последнее обновление: " + cfg.lastUpdated(),
               rowX + 16.0F,
               rowDrawY + 29.0F,
               9.0F,
               this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, rowReveal))
            );
            if (active) {
               String status = "активен";
               int statusColor = Theme.ACCENT;
               float statusW = Fonts.REGULAR.width(status, 9.0F);
               this.text(
                  renderer,
                  Fonts.REGULAR,
                  status,
                  rowX + rowW - 175.0F - statusW,
                  rowDrawY + 22.0F,
                  9.0F,
                  this.alpha(ColorUtil.multiplyAlpha(statusColor, rowReveal))
               );
            }

            float btnY = rowDrawY + 12.0F;
            if (active) {
               ClickGuiScreen.Rect expRect = new ClickGuiScreen.Rect(rowX + rowW - 165.0F, btnY, 20.0F, 20.0F);
               boolean expHover = expRect.contains(mouseX, mouseY);
               float expPress = this.impulseValue("press:CONFIG_EXPORT:" + cfg.name());
               ClickGuiScreen.Rect expPressed = deflated(expRect, expPress * 2.0F);
               int expColor = ColorUtil.lerp(expHover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED, Theme.ACCENT, expPress);
               this.text(
                  renderer,
                  Fonts.PRISMA_ICON,
                  "B",
                  expPressed.x() + 10.0F - Fonts.PRISMA_ICON.width("B", 10.0F) * 0.5F,
                  expPressed.y() + 10.0F + expPress * 0.6F,
                  10.0F,
                  this.alpha(ColorUtil.multiplyAlpha(expColor, rowReveal))
               );
               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_EXPORT, expRect, cfg.name(), null));
               ClickGuiScreen.Rect saveRect = new ClickGuiScreen.Rect(rowX + rowW - 135.0F, btnY, 60.0F, 20.0F);
               this.drawManagerButton(renderer, saveRect, "Сохр.", "press:CONFIG_SAVE:" + cfg.name(), mouseX, mouseY, true, rowReveal);
               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_SAVE, saveRect, cfg.name(), null));
               ClickGuiScreen.Rect loadRect = new ClickGuiScreen.Rect(rowX + rowW - 70.0F, btnY, 60.0F, 20.0F);
               this.drawManagerButton(renderer, loadRect, "Загрузить", "press:CONFIG_LOAD:" + cfg.name(), mouseX, mouseY, true, rowReveal);
               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_LOAD, loadRect, cfg.name(), null));
            } else {
               ClickGuiScreen.Rect expRect = new ClickGuiScreen.Rect(rowX + rowW - 130.0F, btnY, 20.0F, 20.0F);
               boolean expHover = expRect.contains(mouseX, mouseY);
               float expPress = this.impulseValue("press:CONFIG_EXPORT:" + cfg.name());
               ClickGuiScreen.Rect expPressed = deflated(expRect, expPress * 2.0F);
               int expColor = ColorUtil.lerp(expHover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED, Theme.ACCENT, expPress);
               this.text(
                  renderer,
                  Fonts.PRISMA_ICON,
                  "B",
                  expPressed.x() + 10.0F - Fonts.PRISMA_ICON.width("B", 10.0F) * 0.5F,
                  expPressed.y() + 10.0F + expPress * 0.6F,
                  10.0F,
                  this.alpha(ColorUtil.multiplyAlpha(expColor, rowReveal))
               );
               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_EXPORT, expRect, cfg.name(), null));
               ClickGuiScreen.Rect delRect = new ClickGuiScreen.Rect(rowX + rowW - 100.0F, btnY, 20.0F, 20.0F);
               boolean delHover = delRect.contains(mouseX, mouseY);
               float delPress = this.impulseValue("press:CONFIG_DEL:" + cfg.name());
               ClickGuiScreen.Rect delPressed = deflated(delRect, delPress * 1.6F);
               renderer.rounded(
                  delPressed.x(),
                  delPressed.y(),
                  delPressed.w(),
                  delPressed.h(),
                  5.0F,
                  this.alpha(
                     ColorUtil.multiplyAlpha(
                        ColorUtil.lerp(Theme.FIELD, ColorUtil.rgba(255, 100, 100, 30), Math.max(delHover ? 1.0F : 0.0F, delPress)), rowReveal
                     )
                  )
               );
               this.drawTrashBin(
                  renderer,
                  delPressed.x() + 10.0F - Fonts.PRISMA_ICON.width("A", 10.0F) * 0.5F,
                  delPressed.y() + 10.0F + delPress * 0.5F,
                  this.alpha(
                     ColorUtil.multiplyAlpha(
                        ColorUtil.lerp(Theme.TEXT_MUTED, ColorUtil.rgba(255, 100, 100, 255), Math.max(delHover ? 1.0F : 0.0F, delPress)), rowReveal
                     )
                  )
               );
               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_DEL, delRect, cfg.name(), null));
               ClickGuiScreen.Rect loadRect = new ClickGuiScreen.Rect(rowX + rowW - 70.0F, btnY, 60.0F, 20.0F);
               this.drawManagerButton(renderer, loadRect, "Загрузить", "press:CONFIG_LOAD:" + cfg.name(), mouseX, mouseY, true, rowReveal);
               this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CONFIG_LOAD, loadRect, cfg.name(), null));
            }
         }

         currentY += rowH + 8.0F;
      }

      this.contentHeight = currentY + this.scroll - (listY + 2.0F);
      if (listScissor) {
         renderer.popScissor();
      }
   }

   private void drawAccountsManager(Renderer2D renderer, float x, float y, float w, float h, int mouseX, int mouseY, float appear) {
      float winAlpha = appear;
      this.contentViewHeight = h - 42.0F - 14.0F;
      float ctrlY = y + 12.0F;
      ClickGuiScreen.Rect addBtn = new ClickGuiScreen.Rect(x + 16.0F, ctrlY, 76.0F, 22.0F);
      this.drawManagerButton(renderer, addBtn, "+ Добавить", "press:addacc", mouseX, mouseY, true, 1.0F);
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, addBtn, "add_account", null));
      ClickGuiScreen.Rect randomBtn = new ClickGuiScreen.Rect(x + 16.0F + 76.0F + 8.0F, ctrlY, 66.0F, 22.0F);
      this.drawManagerButton(renderer, randomBtn, "Рандом", "press:randacc", mouseX, mouseY, true, 1.0F);
      this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, randomBtn, "random_account", null));
      float listY = y + 42.0F;
      float listH = h - 42.0F - 14.0F;
      float listScissorH = listH - 8.0F;
      boolean listScissor = w > 0.5F && listScissorH > 0.5F;
      if (listScissor) {
         renderer.pushScissor(x, listY, w, listScissorH);
      }

      List<AccountManager.Account> list = AccountManager.INSTANCE.accounts();
      if (!this.search.isBlank()) {
         String query = this.search.toLowerCase(Locale.ROOT);
         list = list.stream().filter(a -> a.username().toLowerCase(Locale.ROOT).contains(query)).toList();
      }

      float rowW = w - 28.0F;
      float rowX = x + 14.0F;
      float currentY = listY + 2.0F - this.scroll;

      for (int i = 0; i < list.size(); i++) {
         AccountManager.Account acc = list.get(i);
         float rowY = currentY;
         float rowH = 44.0F;
         if (rowY + rowH >= listY && rowY <= listY + listH) {
            float rowReveal = Easing.outCubic(Motion.revealIndexed(winAlpha, i, 8, 0.45F));
            float rowDrop = (1.0F - rowReveal) * 9.0F;
            float rowDrawY = rowY + rowDrop;
            boolean active = acc.username().equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
            boolean rowHovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowDrawY && mouseY <= rowDrawY + rowH;
            float rowHover = this.anim("accrow:" + acc.username()).spring(rowHovered ? 1.0F : 0.0F, 320.0F, 26.0F);
            int bg = this.alpha(ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, Easing.clamp01(rowHover)), rowReveal));
            renderer.rounded(rowX, rowDrawY, rowW, rowH, 8.0F, bg);
            if (Easing.clamp01(rowHover) > 0.02F) {
               renderer.roundedOutline(
                  rowX, rowDrawY, rowW, rowH, 8.0F, 1.0F, this.alpha(ColorUtil.rgba(255, 255, 255, Math.round(22.0F * Easing.clamp01(rowHover) * rowReveal)))
               );
            }

            renderer.playerHead(this.skinForUsername(acc.username()), rowX + 10.0F, rowDrawY + 8.0F, 28.0F, 8.0F, 1.0F, 0.0F);
            int nameColor = active ? Theme.ACCENT : Theme.TEXT_PRIMARY;
            this.text(renderer, Fonts.MEDIUM, acc.username(), rowX + 48.0F, rowDrawY + 15.0F, 11.0F, this.alpha(ColorUtil.multiplyAlpha(nameColor, rowReveal)));
            this.text(
               renderer,
               Fonts.REGULAR,
               "Создан: " + acc.createdDate(),
               rowX + 48.0F,
               rowDrawY + 29.0F,
               9.0F,
               this.alpha(ColorUtil.multiplyAlpha(Theme.TEXT_MUTED, rowReveal))
            );
            if (active) {
               String status = "активен";
               int statusColor = Theme.ACCENT;
               float statusW = Fonts.REGULAR.width(status, 9.0F);
               this.text(
                  renderer,
                  Fonts.REGULAR,
                  status,
                  rowX + rowW - 160.0F - statusW,
                  rowDrawY + 22.0F,
                  9.0F,
                  this.alpha(ColorUtil.multiplyAlpha(statusColor, rowReveal))
               );
            }

            float btnY = rowDrawY + 12.0F;
            ClickGuiScreen.Rect favRect = new ClickGuiScreen.Rect(rowX + rowW - 120.0F, btnY, 20.0F, 20.0F);
            boolean favHover = favRect.contains(mouseX, mouseY);
            float favPick = this.impulseValue("pick:fav:" + acc.username());
            float favBounce = (float)Math.sin(favPick * Math.PI) * 3.5F;
            int favColor = acc.favorite()
               ? ColorUtil.lerp(ColorUtil.rgba(255, 215, 0, 255), -1, favPick * 0.6F)
               : (favHover ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
            this.text(
               renderer,
               Fonts.PRISMA_ICON,
               "B",
               favRect.x() + 10.0F - Fonts.PRISMA_ICON.width("B", 10.0F + favBounce) * 0.5F,
               favRect.y() + 10.0F,
               10.0F + favBounce,
               this.alpha(ColorUtil.multiplyAlpha(favColor, rowReveal))
            );
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.ACCOUNT_FAV, favRect, acc.username(), null));
            ClickGuiScreen.Rect delRect = new ClickGuiScreen.Rect(rowX + rowW - 90.0F, btnY, 20.0F, 20.0F);
            boolean delHover = delRect.contains(mouseX, mouseY);
            float delPress = this.impulseValue("press:ACCOUNT_DEL:" + acc.username());
            ClickGuiScreen.Rect delPressed = deflated(delRect, delPress * 1.6F);
            renderer.rounded(
               delPressed.x(),
               delPressed.y(),
               delPressed.w(),
               delPressed.h(),
               5.0F,
               this.alpha(
                  ColorUtil.multiplyAlpha(ColorUtil.lerp(Theme.FIELD, ColorUtil.rgba(255, 100, 100, 30), Math.max(delHover ? 1.0F : 0.0F, delPress)), rowReveal)
               )
            );
            this.drawTrashBin(
               renderer,
               delPressed.x() + 10.0F - Fonts.PRISMA_ICON.width("A", 10.0F) * 0.5F,
               delPressed.y() + 10.0F + delPress * 0.5F,
               this.alpha(
                  ColorUtil.multiplyAlpha(
                     ColorUtil.lerp(Theme.TEXT_MUTED, ColorUtil.rgba(255, 100, 100, 255), Math.max(delHover ? 1.0F : 0.0F, delPress)), rowReveal
                  )
               )
            );
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.ACCOUNT_DEL, delRect, acc.username(), null));
            ClickGuiScreen.Rect loginRect = new ClickGuiScreen.Rect(rowX + rowW - 60.0F, btnY, 50.0F, 20.0F);
            this.drawManagerButton(renderer, loginRect, "Войти", "press:ACCOUNT_LOGIN:" + acc.username(), mouseX, mouseY, true, rowReveal);
            this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.ACCOUNT_LOGIN, loginRect, acc.username(), null));
         }

         currentY += rowH + 8.0F;
      }

      this.contentHeight = currentY + this.scroll - (listY + 2.0F);
      if (listScissor) {
         renderer.popScissor();
      }

      if (this.addingAccount && !this.showAccounts) {
         int overlayColor = ColorUtil.rgba(0, 0, 0, 140);
         renderer.superellipse(this.winX, this.winY, this.winW, this.winH, 26.0F, this.alpha(overlayColor));
         float mw = 220.0F;
         float mh = 110.0F;
         float mx = this.winX + (this.winW - mw) * 0.5F;
         float my = this.winY + (this.winH - mh) * 0.5F;
         renderer.superellipse(mx, my, mw, mh, 12.0F, this.alpha(Theme.WINDOW_BORDER));
         renderer.superellipse(mx + 1.0F, my + 1.0F, mw - 2.0F, mh - 2.0F, 11.0F, this.alpha(Theme.WINDOW));
         this.text(renderer, Fonts.MEDIUM, "Добавить аккаунт", mx + 16.0F, my + 18.0F, 12.0F, Theme.TEXT_PRIMARY);
         float ix = mx + 16.0F;
         float iy = my + 34.0F;
         float iw = mw - 32.0F;
         float ih = 24.0F;
         renderer.rounded(ix, iy, iw, ih, 6.0F, this.alpha(Theme.FIELD));
         String dispName = this.newAccountName.isEmpty() ? "Никнейм..." : this.newAccountName;
         int nameColor = this.newAccountName.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT_PRIMARY;
         this.text(renderer, Fonts.REGULAR, dispName, ix + 8.0F, iy + 12.0F, 10.0F, nameColor);
         if (!this.newAccountName.isEmpty() && System.currentTimeMillis() / 500L % 2L == 0L) {
            float curX = ix + 8.0F + Fonts.REGULAR.width(this.newAccountName, 10.0F) + 1.0F;
            renderer.rect(curX, iy + 6.0F, 1.0F, 12.0F, this.alpha(Theme.ACCENT));
         }

         float btnY = my + 72.0F;
         ClickGuiScreen.Rect addConfirmBtn = new ClickGuiScreen.Rect(mx + 16.0F, btnY, 86.0F, 22.0F);
         boolean addConfirmHover = addConfirmBtn.contains(mouseX, mouseY);
         int addConfirmBg = this.alpha(addConfirmHover ? Theme.ACCENT_SOFT_STRONG : Theme.FIELD);
         renderer.rounded(addConfirmBtn.x(), addConfirmBtn.y(), addConfirmBtn.w(), addConfirmBtn.h(), 5.0F, addConfirmBg);
         this.centeredText(renderer, Fonts.MEDIUM, "Добавить", addConfirmBtn, 9.5F, addConfirmHover ? Theme.ACCENT : Theme.TEXT_PRIMARY);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.ACCOUNT_ADD, addConfirmBtn, null, null));
         ClickGuiScreen.Rect cancelBtn = new ClickGuiScreen.Rect(mx + mw - 16.0F - 86.0F, btnY, 86.0F, 22.0F);
         boolean cancelHover = cancelBtn.contains(mouseX, mouseY);
         int cancelBg = this.alpha(cancelHover ? ColorUtil.rgba(255, 255, 255, 15) : Theme.FIELD);
         renderer.rounded(cancelBtn.x(), cancelBtn.y(), cancelBtn.w(), cancelBtn.h(), 5.0F, cancelBg);
         this.centeredText(renderer, Fonts.MEDIUM, "Отмена", cancelBtn, 9.5F, cancelHover ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
         this.slots.add(new ClickGuiScreen.Slot(ClickGuiScreen.SlotType.CUSTOM, cancelBtn, "cancel_add", null));
      }
   }

   private void drawToggle(Renderer2D renderer, float x, float centerY, boolean enabled, String key) {
      float progress = Easing.clamp01(this.anim(key).update(enabled ? 1.0F : 0.0F, 14.0F));
      float trackW = 23.0F;
      float trackH = 15.0F;
      float trackX = x;
      float trackY = centerY - trackH * 0.5F;
      float radius = trackH * 0.5F;
      int inactiveBg = ColorUtil.rgba(255, 255, 255, 30);
      int activeBg = Theme.ACCENT;
      int currentBg = ColorUtil.lerp(inactiveBg, activeBg, progress);
      renderer.trueRounded(trackX, trackY, trackW, trackH, radius, this.alpha(currentBg));
      float pad = 2.0F;
      float knobH = trackH - pad * 2.0F;
      float travel = trackW - knobH - pad * 2.0F;
      float knobX = trackX + pad + progress * travel;
      float knobY = trackY + pad;
      renderer.trueRounded(knobX, knobY, knobH, knobH, knobH * 0.5F, this.alpha(-1));
   }

   private void drawCategoryIcon(Renderer2D renderer, Category category, float x, float centerY, int color) {
      this.drawCategoryIcon(renderer, category, x, centerY, color, 1.0F);
   }

   private void drawCategoryIcon(Renderer2D renderer, Category category, float x, float centerY, int color, float scale) {
      float centerX = x + 7.0F;
      if (category == Category.EVENTS) {
         float size = 13.5F * scale;
         float iconWidth = Fonts.CALENDAR_ICON.width("A", size);
         FontAlign.drawAtMid(Fonts.CALENDAR_ICON, renderer, "A", centerX - iconWidth * 0.5F, centerY, size, color, 0.5F);
      } else if (category == Category.SWORDS) {
         float iconSize = 15.0F * scale;
         FontAlign.drawAtMid(Fonts.SWORD_ICON, renderer, "A", x, centerY, iconSize, color, 0.31F);
      } else if (category == Category.PVE) {
         float iconSize = 15.0F * scale;
         FontAlign.drawAtMid(Fonts.ICON_NEW, renderer, "q", x, centerY, iconSize, color, 0.31F);
      } else if (category == Category.COSMETICS) {
         float iconSize = 15.0F * scale;
         FontAlign.drawAtMid(Fonts.CATEGORY_ICON, renderer, "h", x, centerY, iconSize, color, 0.31F);
      } else {
         String character = switch (category) {
            case COMBAT -> "E";
            case MOVEMENT -> "D";
            case VISUALS -> "C";
            case PLAYER -> "B";
            case PVE -> "F";
            case SWORDS -> "s";
            case COSMETICS -> "h";
            case MISCELLANEOUS -> "A";
            case EVENTS -> "A";
            case SETTINGS -> "K";
         };
         float iconSize = 15.0F * scale;
         FontAlign.drawAtMid(Fonts.VOLTAGE_ICONS, renderer, character, x, centerY, iconSize, color, 0.31F);
      }
   }

   private void drawCloseCross(Renderer2D renderer, float cx, float cy, float armLength, float thickness, int color) {
      Matrix3x2fStack pose = renderer.poseStack();
      pose.pushMatrix();
      pose.translate(cx * SCALE, cy * SCALE);
      pose.rotate((float) (Math.PI / 4));
      float halfLen = armLength * 0.5F;
      float halfThick = thickness * 0.5F;
      renderer.rounded(-halfLen, -halfThick, armLength, thickness, halfThick, color);
      renderer.rounded(-halfThick, -halfLen, thickness, armLength, halfThick, color);
      pose.popMatrix();
   }

   private void drawTinyCaret(Renderer2D renderer, float x, float y, int color) {
      this.drawTinyCaret(renderer, x, y, color, 0.0F);
   }

   private void drawTinyCaret(Renderer2D renderer, float x, float y, int color, float flip) {
      float f = Easing.clamp01(flip);
      float angle = (float) (Math.PI / 4) * (1.0F - 2.0F * f);
      this.drawCaretStroke(renderer, x + 2.0F, y, angle, color);
      this.drawCaretStroke(renderer, x + 5.0F, y, -angle, color);
   }

   private void drawCaretStroke(Renderer2D renderer, float centerX, float centerY, float angle, int color) {
      Matrix3x2fStack pose = renderer.poseStack();
      pose.pushMatrix();
      pose.translate(centerX * SCALE, centerY * SCALE);
      pose.rotate(angle);
      renderer.rounded(-2.15F, -0.65F, 4.3F, 1.3F, 0.65F, color);
      pose.popMatrix();
   }

   private void text(Renderer2D renderer, FontRenderer font, CharSequence text, float x, float centerY, float size, int color) {
      font.draw(renderer, text, x, FontAlign.top(font, size, centerY), size, this.alpha(color));
   }

   private void centeredText(Renderer2D renderer, FontRenderer font, CharSequence value, ClickGuiScreen.Rect bounds, float size, int color) {
      float x = bounds.x() + (bounds.w() - font.width(value, size)) * 0.5F;
      this.text(renderer, font, value, x, bounds.y() + bounds.h() * 0.5F, size, color);
   }

   private String clip(String value, float size, float maxWidth) {
      FontRenderer font = this.configNameFont(value);
      if (font.width(value, size) <= maxWidth) {
         return value;
      }

      StringBuilder builder = new StringBuilder();
      int i = 0;

      while (i < value.length()) {
         int codePoint = Character.codePointAt(value, i);
         int charCount = Character.charCount(codePoint);
         builder.appendCodePoint(codePoint);
         if (font.width(builder + "...", size) > maxWidth) {
            builder.setLength(Math.max(0, builder.length() - charCount));
            return builder + "...";
         }

         i += charCount;
      }

      return value;
   }

   private String format(double value) {
      if (value == Math.rint(value)) {
         return Integer.toString((int)value);
      }

      String formatted = String.format(Locale.US, "%.2f", value);
      return formatted.replaceAll("0+$", "").replaceAll("\\.$", "");
   }

   private int alpha(int color) {
      return ColorUtil.multiplyAlpha(color, this.frameAlpha);
   }

   private int alpha(int color, float multiplier) {
      return ColorUtil.multiplyAlpha(color, this.frameAlpha * Math.max(0.0F, Math.min(1.0F, multiplier)));
   }

   private boolean isSettingsSlot(ClickGuiScreen.Slot slot) {
      if (this.activeSettingsModule == null) {
         return false;
      } else {
         ClickGuiScreen.SlotType type = slot.type();
         if (type == ClickGuiScreen.SlotType.BOOL
            || type == ClickGuiScreen.SlotType.SLIDER
            || type == ClickGuiScreen.SlotType.MODE
            || type == ClickGuiScreen.SlotType.MODE_OPTION
            || type == ClickGuiScreen.SlotType.MULTI
            || type == ClickGuiScreen.SlotType.MULTI_OPTION
            || type == ClickGuiScreen.SlotType.COLOR
            || type == ClickGuiScreen.SlotType.BIND) {
            return true;
         } else if (type == ClickGuiScreen.SlotType.CUSTOM && slot.a() != null) {
            String str = slot.a().toString();
            return "action_setting".equals(str) || str.startsWith("text_setting") || "close_settings".equals(str);
         } else {
            return false;
         }
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (this.closing) {
         return true;
      }

      double scaledX = event.x() / SCALE;
      double scaledY = event.y() / SCALE;
      if (this.quickSearchModal.isOpen() && this.quickSearchModal.mouseClicked(event, scaledX, scaledY, this.winX, this.winY, this.winW, this.winH)) {
         return true;
      }

      if (this.selected == Category.COSMETICS
         && event.button() == 0
         && this.cosmeticPreviewRect != null
         && this.cosmeticPreviewRect.contains(scaledX, scaledY)) {
         this.draggingCosmeticPreview = true;
         return true;
      }

      if (this.activeColorPicker != null) {
         float popupW = 158.0F;
         float popupH = 177.0F;
         boolean insidePopup = scaledX >= this.colorPickerX
            && scaledX <= this.colorPickerX + popupW
            && scaledY >= this.colorPickerY
            && scaledY <= this.colorPickerY + popupH;
         if (insidePopup) {
            if (event.button() == 0) {
               for (int i = this.slots.size() - 1; i >= 0; i--) {
                  ClickGuiScreen.Slot slot = this.slots.get(i);
                  boolean pickerControl = slot.type() == ClickGuiScreen.SlotType.COLOR_SV
                     || slot.type() == ClickGuiScreen.SlotType.COLOR_HUE
                     || slot.type() == ClickGuiScreen.SlotType.COLOR_ALPHA;
                  if (pickerControl && slot.a() == this.activeColorPicker && slot.rect().contains(scaledX, scaledY)) {
                     this.handleSlot(slot, scaledX, scaledY);
                     return true;
                  }
               }
            }

            return true;
         }

         ClickGuiScreen.Slot clickedSlot = null;

         for (int i = this.slots.size() - 1; i >= 0; i--) {
            ClickGuiScreen.Slot slot = this.slots.get(i);
            if (slot.rect().contains(scaledX, scaledY)) {
               clickedSlot = slot;
               break;
            }
         }

         if (clickedSlot != null && (clickedSlot.type() == ClickGuiScreen.SlotType.COLOR || clickedSlot.type() == ClickGuiScreen.SlotType.APP_COLOR)) {
            if (clickedSlot.a() == this.activeColorPicker) {
               this.activeColorPicker = null;
               return true;
            }

            if (clickedSlot.a() instanceof ColorSetting colorSetting) {
               this.activeColorPicker = colorSetting;
               this.openColorPicker(clickedSlot.rect());
               return true;
            }

            if (clickedSlot.type() == ClickGuiScreen.SlotType.APP_COLOR && clickedSlot.a() instanceof Integer presetColor) {
               this.activeColorPicker = null;
               ClientSettings.setClientColor(presetColor);
               ClientSettings.save();
               return true;
            }
         }

         this.activeColorPicker = null;
      }

      if (this.listeningModuleBind != null) {
         int button = event.button();
         if (button != 0) {
            if (button == 1) {
               this.listeningModuleBind.setBind(-1);
            } else {
               this.listeningModuleBind.setBind(button);
            }
         }

         this.listeningModuleBind = null;
         return true;
      } else if (this.listeningBind != null) {
         int button = event.button();
         if (button != 0) {
            if (button == 1) {
               this.listeningBind.clear();
            } else {
               this.listeningBind.set(button);
            }
         }

         this.listeningBind.setListening(false);
         this.listeningBind = null;

         try {
            if (!ClientCore.INSTANCE.configStorage().isLoading()) {
               ConfigStorage.saveActive();
            }
         } catch (Throwable var15) {
         }

         return true;
      } else {
         this.listeningText = null;
         if (this.draggingSettings) {
            if (event.button() == 1) {
               this.draggingSettings = false;
               this.targetFinalWinX = this.origSettingsWinX;
               this.targetFinalWinY = this.origSettingsWinY;
               return true;
            }

            if (event.button() == 0) {
               this.targetFinalWinX = this.targetSettingsWinX;
               this.targetFinalWinY = this.targetSettingsWinY;
               this.draggingSettings = false;
               return true;
            }
         }

         if (this.activeModeDropdown != null) {
            for (int i = this.slots.size() - 1; i >= 0; i--) {
               ClickGuiScreen.Slot slot = this.slots.get(i);
               if (slot.type() == ClickGuiScreen.SlotType.MODE_OPTION && slot.a() == this.activeModeDropdown && slot.rect().contains(scaledX, scaledY)) {
                  if (event.button() == 0) {
                     this.handleSlot(slot, scaledX, scaledY);
                  }

                  return true;
               }
            }

            this.activeModeDropdown = null;
            this.activeModeAnchor = null;
         }

         if (this.activeMultiDropdown != null) {
            for (int i = this.slots.size() - 1; i >= 0; i--) {
               ClickGuiScreen.Slot slot = this.slots.get(i);
               if (slot.type() == ClickGuiScreen.SlotType.MULTI_OPTION && slot.a() == this.activeMultiDropdown && slot.rect().contains(scaledX, scaledY)) {
                  if (event.button() == 0) {
                     this.handleSlot(slot, scaledX, scaledY);
                  }

                  return true;
               }
            }

            this.activeMultiDropdown = null;
            this.activeMultiAnchor = null;
         }

         if (this.activeSettingsModule != null) {
            boolean insideSettings = scaledX >= this.settingsWinX
               && scaledX <= this.settingsWinX + 230.0F
               && scaledY >= this.settingsWinY
               && scaledY <= this.settingsWinY + this.settingsWinH;
            if (!insideSettings) {
               this.activeSettingsModule = null;
               this.activeModeDropdown = null;
               this.activeModeAnchor = null;
               this.activeMultiDropdown = null;
               this.activeMultiAnchor = null;
               this.activeColorPicker = null;
               this.draggingSettings = false;
               return true;
            }

            if (event.button() == 0) {
               for (int i = this.slots.size() - 1; i >= 0; i--) {
                  ClickGuiScreen.Slot slot = this.slots.get(i);
                  if (this.isSettingsSlot(slot) && slot.rect().contains(scaledX, scaledY) && this.handleSlot(slot, scaledX, scaledY)) {
                     this.anim("press:" + slot.type().name() + ":" + slot.a()).set(1.0F);
                     this.draggingSettings = false;
                     return true;
                  }
               }

               this.draggingSettings = true;
               this.origSettingsWinX = this.settingsWinX;
               this.origSettingsWinY = this.settingsWinY;
               this.dragSettingsOffsetX = (float)(scaledX - this.settingsWinX);
               this.dragSettingsOffsetY = (float)(scaledY - this.settingsWinY);
               this.targetSettingsWinX = this.settingsWinX;
               this.targetSettingsWinY = this.settingsWinY;
               this.smoothDragX = this.settingsWinX;
               this.smoothDragY = this.settingsWinY;
            } else if (event.button() == 1 && this.draggingSettings) {
               this.draggingSettings = false;
               this.targetFinalWinX = this.origSettingsWinX;
               this.targetFinalWinY = this.origSettingsWinY;
               return true;
            }

            return true;
         } else {
            double hudX = event.x();
            double hudY = event.y();
            if (scaledX >= this.winX && scaledX <= this.winX + this.winW && scaledY >= this.winY && scaledY <= this.winY + this.winH) {
               boolean insideClickGui = true;
            } else {
               boolean insideClickGui = false;
            }

            if (event.button() == 0 && scaledX >= this.winX && scaledX <= this.winX + 172.0F && scaledY >= this.winY && scaledY <= this.winY + this.winH) {
               for (int i = this.slots.size() - 1; i >= 0; i--) {
                  ClickGuiScreen.Slot slot = this.slots.get(i);
                  if ((
                        slot.type() == ClickGuiScreen.SlotType.CATEGORY
                           || slot.type() == ClickGuiScreen.SlotType.CUSTOM
                              && (
                                 "accounts".equals(slot.a()) || "configs".equals(slot.a()) || "config_toggle".equals(slot.a()) || "add_config".equals(slot.a())
                              )
                     )
                     && slot.rect().contains(scaledX, scaledY)
                     && this.handleSlot(slot, scaledX, scaledY)) {
                     return true;
                  }
               }
            }

            for (int i = this.slots.size() - 1; i >= 0; i--) {
               ClickGuiScreen.Slot slot = this.slots.get(i);
               if (slot.rect().contains(scaledX, scaledY)) {
                  if (this.addingAccount) {
                     if (event.button() == 0
                        && (
                           slot.type() == ClickGuiScreen.SlotType.ACCOUNT_ADD || slot.type() == ClickGuiScreen.SlotType.CUSTOM && "cancel_add".equals(slot.a())
                        )
                        && this.handleSlot(slot, scaledX, scaledY)) {
                        return true;
                     }
                  } else if (this.addingConfig) {
                     if (event.button() == 0
                        && (
                           slot.type() == ClickGuiScreen.SlotType.CONFIG_ADD
                              || slot.type() == ClickGuiScreen.SlotType.CUSTOM && "cancel_add_config".equals(slot.a())
                        )
                        && this.handleSlot(slot, scaledX, scaledY)) {
                        return true;
                     }
                  } else {
                     if (event.button() == 1 && slot.type() == ClickGuiScreen.SlotType.ACCOUNT_LOGIN) {
                        AccountManager.INSTANCE.remove((String)slot.a());
                        this.accountDropdownOpen = false;
                        return true;
                     }

                     if (event.button() == 0) {
                        if (slot.type() == ClickGuiScreen.SlotType.CUSTOM && "module_move".equals(slot.a())) {
                           Module module = (Module)slot.b();
                           if (module.hasSettings()) {
                              if (this.activeSettingsModule != module) {
                                 this.openOrToggleSettings(module, scaledX, scaledY);
                              }

                              this.draggingSettings = true;
                              this.origSettingsWinX = this.settingsWinX;
                              this.origSettingsWinY = this.settingsWinY;
                              this.dragSettingsOffsetX = 115.0F;
                              this.dragSettingsOffsetY = 16.0F;
                              this.targetSettingsWinX = (float)(scaledX - this.dragSettingsOffsetX);
                              this.targetSettingsWinY = (float)(scaledY - this.dragSettingsOffsetY);
                              this.clampTargetSettingsWindowPosition();
                              return true;
                           }
                        }

                        if (slot.type() == ClickGuiScreen.SlotType.CUSTOM && "close_settings".equals(slot.a())) {
                           this.activeSettingsModule = null;
                           this.activeModeDropdown = null;
                           this.activeMultiDropdown = null;
                           this.activeColorPicker = null;
                           this.impulse("press:setclose");
                           return true;
                        }

                        if (slot.type() == ClickGuiScreen.SlotType.CUSTOM && "module_gear".equals(slot.a())) {
                           Module gearModule = (Module)slot.b();
                           if (gearModule.hasSettings()) {
                              this.openOrToggleSettings(gearModule, scaledX, scaledY);
                           }

                           return true;
                        }

                        if (slot.type() == ClickGuiScreen.SlotType.CUSTOM && "module_row".equals(slot.a())) {
                           Module module = (Module)slot.b();
                           module.toggle();
                           this.anim("flash:" + module.name()).set(1.0F);
                           this.impulse("press:row:" + module.name());
                           this.impulse("ripple:" + module.name());
                           return true;
                        }

                        if (this.handleSlot(slot, scaledX, scaledY)) {
                           this.anim("press:" + slot.type().name() + ":" + slot.a()).set(1.0F);
                           if (slot.type() != ClickGuiScreen.SlotType.SLIDER
                              && slot.type() != ClickGuiScreen.SlotType.COLOR_SV
                              && slot.type() != ClickGuiScreen.SlotType.COLOR_HUE
                              && slot.type() != ClickGuiScreen.SlotType.COLOR_ALPHA) {
                              try {
                                 if (!ClientCore.INSTANCE.configStorage().isLoading()) {
                                    ConfigStorage.saveActive();
                                 }
                              } catch (Throwable var16) {
                              }
                           }

                           return true;
                        }
                     } else if (event.button() == 1) {
                        if (slot.type() == ClickGuiScreen.SlotType.CUSTOM && "module_row".equals(slot.a())) {
                           Module module = (Module)slot.b();
                           if (this.activeSettingsModule == module) {
                              this.activeSettingsModule = null;
                              this.activeModeDropdown = null;
                              this.activeMultiDropdown = null;
                              return true;
                           }

                           if (!module.hasSettings()) {
                              return true;
                           }

                           this.openOrToggleSettings(module, scaledX, scaledY);
                           return true;
                        }
                     } else if (event.button() == 2 && slot.type() == ClickGuiScreen.SlotType.CUSTOM && "module_row".equals(slot.a())) {
                        Module module = (Module)slot.b();
                        this.listeningModuleBind = module;
                        return true;
                     }
                  }
               }
            }

            return super.mouseClicked(event, doubleClick);
         }
      }
   }

   private boolean handleSlot(ClickGuiScreen.Slot slot, double mx, double my) {
      switch (slot.type()) {
         case CATEGORY:
            Category target = (Category)slot.a();
            if (target == this.selected && !this.showAccounts && !this.showConfigs) {
               return true;
            }

            if (target != this.selected) {
               this.categoryDirection = target.ordinal() > this.selected.ordinal() ? 1.0F : -1.0F;
            }

            this.selected = target;
            this.showAccounts = false;
            this.showConfigs = false;
            this.activeSettingsModule = null;
            this.activeColorPicker = null;
            this.activeModeDropdown = null;
            this.activeMultiDropdown = null;
            this.search = "";
            this.scroll = 0.0F;
            this.scrollTarget = 0.0F;
            this.categoryFade.set(0.0F);
            if (target != Category.SETTINGS) {
               lastSelectedCategory = target;
               ClientSettings.setLastCategory(target.name());
            }

            return true;
         case TOGGLE:
            Module toggledModule = (Module)slot.a();
            toggledModule.toggle();
            this.anim("flash:" + toggledModule.name()).set(1.0F);
            this.impulse("press:row:" + toggledModule.name());
            this.impulse("ripple:" + toggledModule.name());
            return true;
         case EXPAND:
            Module module = (Module)slot.a();
            if (!module.hasSettings() && this.activeSettingsModule != module) {
               return true;
            }

            this.openOrToggleSettings(module, mx, my);
            return true;
         case BOOL:
            ((BooleanSetting)slot.a()).toggle();
            return true;
         case SLIDER:
            this.draggingSlider = (SliderSetting)slot.a();
            this.draggingSliderRect = slot.rect();
            this.draggingSlider.setFromFraction((mx - this.draggingSliderRect.x()) / this.draggingSliderRect.w());
            return true;
         case MODE: {
            ModeSetting mode = (ModeSetting)slot.a();
            ClickGuiScreen.Rect anchor = (ClickGuiScreen.Rect)slot.b();
            if (this.activeModeDropdown == mode) {
               this.activeModeDropdown = null;
               this.activeModeAnchor = null;
            } else {
               this.activeModeDropdown = mode;
               this.activeModeAnchor = anchor;
               this.activeMultiDropdown = null;
               this.activeMultiAnchor = null;
               this.activeColorPicker = null;
            }

            this.impulse("press:MODE:" + System.identityHashCode(mode));
            return true;
         }
         case MODE_OPTION: {
            ModeSetting mode = (ModeSetting)slot.a();
            String option = (String)slot.b();
            int targetIndex = mode.modes().indexOf(option);
            int currentIndex = mode.modes().indexOf(mode.get());
            this.impulse("press:MODE_OPTION:" + System.identityHashCode(mode) + ":" + option);
            mode.cycle(targetIndex - currentIndex);
            this.activeModeDropdown = null;
            this.activeModeAnchor = null;
            return true;
         }
         case MULTI:
            MultiSetting multi = (MultiSetting)slot.a();
            ClickGuiScreen.Rect anchor = (ClickGuiScreen.Rect)slot.b();
            if (this.activeMultiDropdown == multi) {
               this.activeMultiDropdown = null;
               this.activeMultiAnchor = null;
            } else {
               this.activeMultiDropdown = multi;
               this.activeMultiAnchor = anchor;
               this.activeModeDropdown = null;
               this.activeModeAnchor = null;
               this.activeColorPicker = null;
            }

            this.impulse("press:MULTI:" + System.identityHashCode(multi));
            return true;
         case MULTI_OPTION:
            ((MultiSetting)slot.a()).toggle((String)slot.b());
            this.impulse("press:MULTI_OPTION:" + System.identityHashCode(slot.a()) + ":" + slot.b());
            return true;
         case COLOR:
            if (this.activeColorPicker == slot.a()) {
               this.activeColorPicker = null;
            } else {
               this.activeColorPicker = (ColorSetting)slot.a();
               this.activeModeDropdown = null;
               this.activeMultiDropdown = null;
               this.openColorPicker(slot.rect());
            }

            return true;
         case COLOR_PALETTE:
            ((ColorSetting)slot.a()).set(BLADE_COLOR_PALETTE[(Integer)slot.b()]);
            this.activeColorPicker = null;
            return true;
         case COLOR_SV:
         case COLOR_HUE:
         case COLOR_ALPHA:
            this.draggingColor = (ColorSetting)slot.a();
            this.draggingColorMode = slot.type() == ClickGuiScreen.SlotType.COLOR_SV ? 1 : (slot.type() == ClickGuiScreen.SlotType.COLOR_HUE ? 2 : 3);
            this.draggingColorRect = slot.rect();
            this.applyColor(mx, my);
            return true;
         case BIND:
            this.listeningBind = (BindSetting)slot.a();
            this.listeningBind.setListening(true);
            return true;
         case SEARCH:
            this.impulse("press:searchbtn");
            this.quickSearchModal.toggle();
            return true;
         case THEME_PRESET:
            Theme.applyTheme((Theme.ThemePreset)slot.a());
            ClientSettings.save();

            try {
               if (!ClientCore.INSTANCE.configStorage().isLoading()) {
                  ConfigStorage.saveActive();
               }
            } catch (Throwable var15) {
            }

            return true;
         case CUSTOM:
            if ("close_settings".equals(slot.a())) {
               this.activeSettingsModule = null;
               this.activeModeDropdown = null;
               this.activeMultiDropdown = null;
               this.activeColorPicker = null;
               this.impulse("press:setclose");
               return true;
            }

            if ("config_toggle".equals(slot.a())) {
               this.impulse("press:cfgbtn");
               this.configDropdownOpen = !this.configDropdownOpen;
               this.accountDropdownOpen = false;
            } else if ("account_toggle".equals(slot.a()) || "accounts".equals(slot.a())) {
               this.showAccounts = true;
               this.showConfigs = false;
               this.accountDropdownOpen = false;
               AccountManager.INSTANCE.synchronizeWithIas();
               this.selected = Category.SETTINGS;
               this.activeSettingsModule = null;
               this.search = "";
               this.scroll = 0.0F;
               this.scrollTarget = 0.0F;
               this.categoryFade.set(0.0F);
            } else if ("add_account".equals(slot.a())) {
               this.accountDropdownOpen = false;
               this.addingAccount = true;
               this.newAccountName = "";
            } else if ("cancel_add".equals(slot.a())) {
               this.impulse("press:cancelacc");
               this.addingAccount = false;
               this.newAccountName = "";
            } else if ("random_account".equals(slot.a())) {
               this.impulse("press:randacc");
               AccountManager.INSTANCE.addRandom();
            } else if ("sync_ias".equals(slot.a())) {
               this.impulse("press:syncias");
               AccountManager.INSTANCE.synchronizeWithIas();
            } else if ("configs".equals(slot.a())) {
               this.showConfigs = !this.showConfigs;
               this.showAccounts = false;
               this.activeSettingsModule = null;
               this.search = "";
               this.scroll = 0.0F;
               this.scrollTarget = 0.0F;
               this.categoryFade.set(0.0F);
            } else if ("add_config".equals(slot.a())) {
               this.impulse("press:addcfg");
               this.addingConfig = true;
               this.newConfigName = "";
               this.configDropdownOpen = false;
            } else if ("cancel_add_config".equals(slot.a())) {
               this.impulse("press:cancelcfg");
               this.addingConfig = false;
               this.newConfigName = "";
            } else if ("configs_dir".equals(slot.a())) {
               this.impulse("press:dirbtn");

               try {
                  new ProcessBuilder("explorer.exe", ClientCore.INSTANCE.configStorage().getDir().getAbsolutePath()).start();
               } catch (Exception e) {
                  e.printStackTrace();
               }
            } else if ("action_setting".equals(slot.a())) {
               this.impulse("press:action:" + System.identityHashCode(slot.b()));
               ((ActionSetting)slot.b()).run();
            } else if (slot.a() != null && ((String)slot.a()).startsWith("text_setting:")) {
               this.listeningText = (TextSetting)slot.b();
            }

            return true;
         case ACCOUNT_FAV:
            AccountManager.INSTANCE.toggleFavorite((String)slot.a());
            this.impulse("pick:fav:" + slot.a());
            return true;
         case ACCOUNT_DEL:
            if ("all".equals(slot.b())) {
               String activeName = Minecraft.getInstance().getUser().getName();

               for (AccountManager.Account acc : new ArrayList<>(AccountManager.INSTANCE.accounts())) {
                  if (!acc.username().equalsIgnoreCase(activeName)) {
                     AccountManager.INSTANCE.remove(acc.username());
                  }
               }
            } else {
               AccountManager.INSTANCE.remove((String)slot.a());
            }

            return true;
         case ACCOUNT_LOGIN:
            AccountManager.INSTANCE.login((String)slot.a());
            return true;
         case ACCOUNT_ADD:
            if (!this.newAccountName.isBlank()) {
               AccountManager.INSTANCE.add(this.newAccountName.trim());
            }

            this.impulse("press:ACCOUNT_ADD");
            this.addingAccount = false;
            this.newAccountName = "";
            return true;
         case CONFIG_LOAD: {
            String cfgName = (String)slot.a();

            try {
               ClientCore.INSTANCE.configStorage().loadConfig(cfgName);
               this.configDropdownOpen = false;
               ChatUtils.sendMessage("Конфиг \"" + cfgName + "\" успешно загружен!");
            } catch (Exception e) {
               ChatUtils.sendMessage("Ошибка при загрузке конфига!");
               e.printStackTrace();
            }

            return true;
         }
         case CONFIG_SAVE: {
            String cfgName = (String)slot.a();

            try {
               ClientCore.INSTANCE.configStorage().saveConfig(cfgName);
               ChatUtils.sendMessage("Конфиг \"" + cfgName + "\" успешно сохранён!");
            } catch (Exception e) {
               ChatUtils.sendMessage("Ошибка при сохранении конфига!");
               e.printStackTrace();
            }

            return true;
         }
         case CONFIG_DEL: {
            String cfgName = (String)slot.a();
            ClientCore.INSTANCE.configStorage().deleteConfig(cfgName);
            this.configDropdownOpen = false;
            ChatUtils.sendMessage("Конфиг \"" + cfgName + "\" успешно удалён!");
            return true;
         }
         case CONFIG_ADD:
            if (!this.newConfigName.isBlank()) {
               try {
                  ClientCore.INSTANCE.configStorage().saveConfig(this.newConfigName.trim());
                  ChatUtils.sendMessage("Конфиг \"" + this.newConfigName.trim() + "\" успешно создан!");
               } catch (Exception e) {
                  ChatUtils.sendMessage("Ошибка при создании конфига!");
                  e.printStackTrace();
               }
            }

            this.impulse("press:CONFIG_ADD");
            this.addingConfig = false;
            this.newConfigName = "";
            this.configDropdownOpen = true;
            return true;
         case CONFIG_EXPORT: {
            String cfgName = (String)slot.a();

            try {
               File file = new File(ClientCore.INSTANCE.configStorage().getDir(), cfgName + ".voltage");
               if (file.exists()) {
                  Minecraft.getInstance().keyboardHandler.setClipboard(file.getAbsolutePath());
                  ChatUtils.sendMessage("Путь к файлу конфигурации скопирован в буфер обмена!");
               }
            } catch (Exception var10) {
            }

            return true;
         }
         case APP_COLOR:
            if (slot.a() instanceof ColorSetting color) {
               if (this.activeColorPicker == color) {
                  this.activeColorPicker = null;
               } else {
                  this.activeColorPicker = color;
                  this.openColorPicker(slot.rect());
               }
            } else {
               this.activeColorPicker = null;
               ClientSettings.setClientColor((Integer)slot.a());
            }

            ClientSettings.save();
            return true;
         case APP_LANGUAGE:
            if ("menu".equals(slot.a())) {
               this.languageMenuOpen = !this.languageMenuOpen;
            } else {
               ClientSettings.setLanguage((ClientSettings.Language)slot.a());
               this.languageMenuOpen = false;
               this.impulse("press:APP_LANGUAGE:" + slot.a());
            }

            return true;
         case APP_DEV:
            ClientSettings.setDeveloperMode(!ClientSettings.developerMode());
            this.impulse("press:APP_DEV");
            ClientSettings.save();
            return true;
         case APP_BLUR:
         case APP_DENSITY:
         case APP_SCALE:
         case APP_MOTION:
            this.draggingAppSlider = slot.type() == ClickGuiScreen.SlotType.APP_BLUR
               ? 1
               : (slot.type() == ClickGuiScreen.SlotType.APP_DENSITY ? 2 : (slot.type() == ClickGuiScreen.SlotType.APP_SCALE ? 3 : 4));
            this.applyAppSlider(slot, mx);
            return true;
         case APP_PERFORMANCE:
            if ("menu".equals(slot.a())) {
               this.performanceMenuAnchor = slot.rect();
               this.performanceMenuOpen = !this.performanceMenuOpen;
               this.impulse("press:perfchip");
            } else {
               ClientSettings.setFpsBoost((Boolean)slot.a());
               this.performanceMenuOpen = false;
               this.impulse("press:perf:" + slot.a());
            }

            return true;
         case EVENT_SERVER_RCT:
            int server = (Integer)slot.a();
            if (server > 0) {
               ClientCore.INSTANCE.rct().reconnect(server);
               this.onClose();
            }

            return true;
         case EVENT_REFRESH:
            this.impulse("press:eventswitch");
            HolyEventsTracker.INSTANCE.toggleServer();
            return true;
         case SWORD_SELECT:
            String sword = (String)slot.a();
            this.impulse("press:SWORD_SELECT:" + sword.toLowerCase(Locale.ROOT));
            if ("None".equalsIgnoreCase(sword)) {
               if (ItemReplacer.INSTANCE != null) {
                  ItemReplacer.INSTANCE.model.set("None");
               }
            } else if (ItemReplacer.INSTANCE != null) {
               ItemReplacer.INSTANCE.model.set(sword);
               if (!ItemReplacer.INSTANCE.isEnabled()) {
                  ItemReplacer.INSTANCE.setEnabled(true);
               }
            }

            return true;
         case COSMETIC_SELECT:
            CosmeticEntry cosmetic = (CosmeticEntry)slot.a();
            this.impulse("press:COSMETIC:" + cosmetic.slug());
            CosmeticCatalog.INSTANCE.equip(cosmetic);
            return true;
         case COSMETIC_TAB:
            this.cosmeticTab = (CosmeticCategory)slot.a();
            this.scroll = 0.0F;
            this.scrollTarget = 0.0F;
            return true;
         case COSMETIC_CLEAR:
            CosmeticCategory cosmeticCategory = (CosmeticCategory)slot.a();
            if (cosmeticCategory != null) {
               CosmeticCatalog.INSTANCE.unequip(cosmeticCategory);
            }

            return true;
         default:
            return false;
      }
   }

   private <T> void toggle(Set<T> set, T value) {
      if (!set.remove(value)) {
         set.add(value);
      }
   }

   private void applyAppSlider(ClickGuiScreen.Slot slot, double mx) {
      float[] range = (float[])slot.a();
      float fraction = Math.max(0.0F, Math.min(1.0F, (float)((mx - slot.rect().x()) / slot.rect().w())));
      float value = range[0] + (range[1] - range[0]) * fraction;
      if (slot.type() == ClickGuiScreen.SlotType.APP_BLUR) {
         ClientSettings.setBlurStrength(value);
      } else if (slot.type() == ClickGuiScreen.SlotType.APP_DENSITY) {
         ClientSettings.setGlassDensity(value);
      } else if (slot.type() == ClickGuiScreen.SlotType.APP_SCALE) {
         ClientSettings.setUiScale(value);
      } else if (slot.type() == ClickGuiScreen.SlotType.APP_MOTION) {
         ClientSettings.setMotionSpeed(value);
      }

      ClientSettings.save();
   }

   private void applyColor(double mx, double my) {
      if (this.draggingColor != null) {
         float fx = ColorUtil.clamp01((float)((mx - this.draggingColorRect.x()) / this.draggingColorRect.w()));
         float fy = ColorUtil.clamp01((float)((my - this.draggingColorRect.y()) / this.draggingColorRect.h()));
         if (this.draggingColorMode == 1) {
            this.draggingColor.setSaturation(fx);
            this.draggingColor.setBrightness(1.0F - fy);
         } else if (this.draggingColorMode == 2) {
            this.draggingColor.setHue(fy);
         } else if (this.draggingColorMode == 3) {
            this.draggingColor.setAlpha(1.0F - fy);
         }

         this.syncCustomAccent(this.draggingColor);
      }
   }

   private void openColorPicker(ClickGuiScreen.Rect anchor) {
      float popupW = 158.0F;
      float popupH = 177.0F;
      this.anim("color_picker_open").set(0.0F);
      float maxW = this.width / SCALE;
      float maxH = this.height / SCALE;
      float popX = anchor.x() + anchor.w() * 0.5F - 79.0F;
      popX = Math.max(8.0F, Math.min(maxW - 158.0F - 8.0F, popX));
      float popY = anchor.y() + anchor.h() + 6.0F;
      if (popY + 177.0F > maxH - 8.0F) {
         popY = anchor.y() - 177.0F - 6.0F;
      }

      popY = Math.max(8.0F, Math.min(maxH - 177.0F - 8.0F, popY));
      this.colorPickerX = popX;
      this.colorPickerY = popY;
   }

   private void syncCustomAccent(ColorSetting color) {
      if (color == this.customAccentColor) {
         ClientSettings.setCustomAccentColor(color.get());
         ClientSettings.setClientColor(color.get());
         ClientSettings.save();
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (this.closing) {
         return true;
      }

      if (this.draggingCosmeticPreview) {
         this.cosmeticPreviewYaw += (float)(dragX / SCALE) * 0.9F;
         return true;
      }

      double scaledX = event.x() / SCALE;
      double scaledY = event.y() / SCALE;
      if (this.draggingSlider != null) {
         this.draggingSlider.setFromFraction((scaledX - this.draggingSliderRect.x()) / this.draggingSliderRect.w());
         return true;
      }

      if (this.draggingColor != null) {
         this.applyColor(scaledX, scaledY);
         return true;
      }

      if (this.draggingAppSlider != 0) {
         for (int i = this.slots.size() - 1; i >= 0; i--) {
            ClickGuiScreen.Slot slot = this.slots.get(i);
            if (this.draggingAppSlider == 1 && slot.type() == ClickGuiScreen.SlotType.APP_BLUR
               || this.draggingAppSlider == 2 && slot.type() == ClickGuiScreen.SlotType.APP_DENSITY
               || this.draggingAppSlider == 3 && slot.type() == ClickGuiScreen.SlotType.APP_SCALE
               || this.draggingAppSlider == 4 && slot.type() == ClickGuiScreen.SlotType.APP_MOTION) {
               this.applyAppSlider(slot, scaledX);
               return true;
            }
         }
      }

      if (this.draggingSettings) {
         this.targetSettingsWinX = (float)(scaledX - this.dragSettingsOffsetX);
         this.targetSettingsWinY = (float)(scaledY - this.dragSettingsOffsetY);
         this.clampTargetSettingsWindowPosition();
         return true;
      } else {
         return super.mouseDragged(event, dragX, dragY);
      }
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (this.closing) {
         return true;
      }

      this.draggingCosmeticPreview = false;
      boolean saveUiPreferences = this.draggingAppSlider != 0 || this.draggingColor != null;
      if (this.draggingSlider != null) {
         this.draggingSlider.snap();
      }

      if (this.draggingSlider != null || this.draggingColor != null) {
         try {
            if (!ClientCore.INSTANCE.configStorage().isLoading()) {
               ConfigStorage.saveActive();
            }
         } catch (Throwable var4) {
         }
      }

      if (this.draggingSettings) {
         this.targetFinalWinX = this.targetSettingsWinX;
         this.targetFinalWinY = this.targetSettingsWinY;
         this.draggingSettings = false;
      }

      this.draggingAppSlider = 0;
      this.draggingSlider = null;
      this.draggingColor = null;
      this.draggingColorMode = 0;
      if (saveUiPreferences) {
         ClientSettings.save();
      }

      return super.mouseReleased(event);
   }

   public boolean mouseScrolled(double mx, double my, double amountX, double amountY) {
      if (this.closing) {
         return true;
      }

      double scaledX = mx / SCALE;
      double scaledY = my / SCALE;
      float scaledWidth = this.width / SCALE;
      float scaledHeight = this.height / SCALE;
      if (this.quickSearchModal.isOpen() && this.quickSearchModal.mouseScrolled(scaledX, scaledY, amountY, this.winX, this.winY, this.winW, this.winH)) {
         return true;
      }

      if (this.accountDropdownOpen) {
         float anchorX = this.winX + 172.0F + 14.0F + 156.0F + 8.0F;
         float anchorY = this.winY + 11.0F;
         List<AccountManager.Account> accounts = AccountManager.INSTANCE.accounts();
         int visible = Math.min(accounts.size(), 6);
         ClickGuiScreen.Rect popup = new ClickGuiScreen.Rect(anchorX, anchorY + 33.0F, 190.0F, 42.0F + Math.max(1, visible) * 25.0F);
         if (popup.contains(scaledX, scaledY)) {
            float maxFirst = Math.max(0, accounts.size() - visible);
            this.accountDropdownScroll = Math.max(0.0F, Math.min(maxFirst, this.accountDropdownScroll - (float)amountY));
            return true;
         }
      }

      if (scaledX >= this.winX && scaledX <= this.winX + 172.0F && scaledY >= this.winY && scaledY <= this.winY + this.winH) {
         float totalSidebarH = 330.0F;
         float viewSidebarH = Math.max(0.0F, this.winH - 55.0F - 8.0F - 54.0F);
         float maxSidebarScroll = Math.max(0.0F, totalSidebarH - viewSidebarH);
         this.sidebarScrollTarget = Math.max(0.0F, Math.min(maxSidebarScroll, this.sidebarScrollTarget - (float)amountY * 20.0F));
         return true;
      }

      if (this.activeSettingsModule != null && this.isInsideSettingsWindow(scaledX, scaledY)) {
         this.applySettingsWheel(amountY);
         return true;
      }

      if (this.activeSettingsModule != null && this.settingsHasOverflow()) {
         this.applySettingsWheel(amountY);
         return true;
      }

      float maxScroll = Math.max(0.0F, this.contentHeight - this.contentViewHeight);
      float rawTarget = this.scrollTarget - (float)amountY * 31.0F;
      if (rawTarget < 0.0F) {
         rawTarget *= 0.32F;
      } else if (rawTarget > maxScroll) {
         rawTarget = maxScroll + (rawTarget - maxScroll) * 0.32F;
      }

      this.scrollTarget = Math.min(maxScroll + 30.0F, rawTarget);
      return true;
   }

   private void applySettingsWheel(double amountY) {
      float maxScroll = this.settingsMaxScroll();
      if (!(maxScroll <= 0.5F)) {
         float rawTarget = this.settingsScrollTarget - (float)amountY * 36.0F;
         if (rawTarget < 0.0F) {
            rawTarget *= 0.32F;
         } else if (rawTarget > maxScroll) {
            rawTarget = maxScroll + (rawTarget - maxScroll) * 0.32F;
         }

         this.settingsScrollTarget = Math.min(maxScroll + 26.0F, rawTarget);
      }
   }

   private float settingsMaxScroll() {
      return this.activeSettingsModule == null
         ? 0.0F
         : Math.max(0.0F, this.measureSettingsContentHeight(this.activeSettingsModule) - this.settingsViewportHeight());
   }

   private boolean settingsHasOverflow() {
      return this.settingsMaxScroll() > 0.5F;
   }

   public boolean charTyped(CharacterEvent event) {
      if (this.closing) {
         return true;
      }

      if (this.quickSearchModal.isOpen() && this.quickSearchModal.charTyped(event)) {
         return true;
      }

      if (this.listeningText != null) {
         String string = event.codepointAsString();
         if (!string.isEmpty() && event.codepoint() >= 32) {
            String val = this.listeningText.get();
            if (val.length() < 128) {
               this.listeningText.set(val + string);
            }

            return true;
         } else {
            return true;
         }
      } else {
         if (this.listeningBind != null) {
            return true;
         }

         if (this.addingAccount) {
            String string = event.codepointAsString();
            if (!string.isEmpty() && string.matches("[A-Za-z0-9_]") && this.newAccountName.codePointCount(0, this.newAccountName.length()) < 16) {
               this.newAccountName = this.newAccountName + string;
               return true;
            } else {
               return true;
            }
         } else if (this.addingConfig) {
            String string = event.codepointAsString();
            if (!string.isEmpty() && event.codepoint() >= 32 && this.newConfigName.codePointCount(0, this.newConfigName.length()) < 16) {
               this.newConfigName = this.newConfigName + string;
               return true;
            } else {
               return true;
            }
         } else {
            String string = event.codepointAsString();
            return !string.isEmpty() && event.codepoint() >= 32 ? true : super.charTyped(event);
         }
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (this.closing) {
         return true;
      }

      if (event.key() == 70 && (event.modifiers() & 2) != 0) {
         this.quickSearchModal.toggle();
         return true;
      }

      if (this.quickSearchModal.isOpen() && this.quickSearchModal.keyPressed(event)) {
         return true;
      }

      if (this.listeningText != null) {
         if (event.key() == 86 && (event.modifiers() & 2) != 0) {
            String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();
            if (clipboard != null) {
               String pasted = clipboard.replaceAll("[\\r\\n\\t]+", " ");
               String value = this.listeningText.get();
               int remaining = Math.max(0, 128 - value.length());
               this.listeningText.set(value + pasted.substring(0, Math.min(remaining, pasted.length())));
            }

            return true;
         } else if (event.key() == 259) {
            String val = this.listeningText.get();
            if (!val.isEmpty()) {
               this.listeningText.set(val.substring(0, val.length() - 1));
            }

            return true;
         } else {
            if (event.key() != 257 && event.key() != 256) {
               return true;
            }

            this.listeningText = null;

            try {
               if (!ClientCore.INSTANCE.configStorage().isLoading()) {
                  ConfigStorage.saveActive();
               }
            } catch (Exception e) {
               e.printStackTrace();
            }

            return true;
         }
      } else if (this.listeningModuleBind != null) {
         if (event.key() != 256 && event.key() != 261) {
            this.listeningModuleBind.setBind(event.key());
         } else {
            this.listeningModuleBind.setBind(-1);
         }

         this.listeningModuleBind = null;
         return true;
      } else if (this.listeningBind == null) {
         if (this.addingAccount) {
            if (event.key() == 86 && (event.modifiers() & 2) != 0) {
               String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();
               if (clipboard != null) {
                  String sanitized = clipboard.replaceAll("[^A-Za-z0-9_]", "");
                  int remaining = 16 - this.newAccountName.codePointCount(0, this.newAccountName.length());
                  if (remaining > 0 && !sanitized.isEmpty()) {
                     int end = sanitized.offsetByCodePoints(0, Math.min(remaining, sanitized.codePointCount(0, sanitized.length())));
                     this.newAccountName = this.newAccountName + sanitized.substring(0, end);
                  }
               }

               return true;
            } else if (event.key() == 259 && !this.newAccountName.isEmpty()) {
               int last = this.newAccountName.offsetByCodePoints(this.newAccountName.length(), -1);
               this.newAccountName = this.newAccountName.substring(0, last);
               return true;
            } else if (event.key() == 257 && !this.newAccountName.isBlank()) {
               AccountManager.INSTANCE.add(this.newAccountName.trim());
               this.addingAccount = false;
               this.newAccountName = "";
               return true;
            } else if (event.key() == 256) {
               this.addingAccount = false;
               this.newAccountName = "";
               return true;
            } else {
               return true;
            }
         } else if (this.addingConfig) {
            if (event.key() == 86 && (event.modifiers() & 2) != 0) {
               String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();
               if (clipboard != null && !clipboard.isEmpty()) {
                  String pasted = clipboard.replaceAll("[\\r\\n\\t]+", " ").trim();
                  int remaining = Math.max(0, 16 - this.newConfigName.codePointCount(0, this.newConfigName.length()));
                  if (remaining > 0 && !pasted.isEmpty()) {
                     int pastedPoints = pasted.codePointCount(0, pasted.length());
                     int end = pasted.offsetByCodePoints(0, Math.min(remaining, pastedPoints));
                     this.newConfigName = this.newConfigName + pasted.substring(0, end);
                  }
               }

               return true;
            } else {
               if (event.key() == 259 && !this.newConfigName.isEmpty()) {
                  int last = this.newConfigName.offsetByCodePoints(this.newConfigName.length(), -1);
                  this.newConfigName = this.newConfigName.substring(0, last);
                  return true;
               }

               if (event.key() == 257 && !this.newConfigName.isBlank()) {
                  try {
                     ClientCore.INSTANCE.configStorage().saveConfig(this.newConfigName.trim());
                     ChatUtils.sendMessage("Конфиг \"" + this.newConfigName.trim() + "\" успешно создан!");
                  } catch (Exception e) {
                     ChatUtils.sendMessage("Ошибка при создании конфига!");
                     e.printStackTrace();
                  }

                  this.addingConfig = false;
                  this.newConfigName = "";
                  return true;
               } else if (event.key() == 256) {
                  this.addingConfig = false;
                  this.newConfigName = "";
                  return true;
               } else {
                  return true;
               }
            }
         } else {
            if (event.key() == 256) {
               if (this.activeModeDropdown != null) {
                  this.activeModeDropdown = null;
                  this.activeModeAnchor = null;
                  return true;
               }

               if (this.activeMultiDropdown != null) {
                  this.activeMultiDropdown = null;
                  this.activeMultiAnchor = null;
                  return true;
               }

               if (this.activeColorPicker != null) {
                  this.activeColorPicker = null;
                  return true;
               }

               if (this.activeSettingsModule != null) {
                  this.activeSettingsModule = null;
                  return true;
               }

               if (this.draggingSettings) {
                  this.draggingSettings = false;
                  this.targetFinalWinX = this.origSettingsWinX;
                  this.targetFinalWinY = this.origSettingsWinY;
                  return true;
               }
            }

            if (event.key() != 256 && event.key() != 344) {
               return super.keyPressed(event);
            }

            this.onClose();
            return true;
         }
      } else {
         if (event.key() != 256 && event.key() != 261) {
            this.listeningBind.set(event.key());
         } else {
            this.listeningBind.clear();
         }

         this.listeningBind.setListening(false);
         this.listeningBind = null;

         try {
            if (!ClientCore.INSTANCE.configStorage().isLoading()) {
               ConfigStorage.saveActive();
            }
         } catch (Throwable var8) {
         }

         return true;
      }
   }

   private record Rect(float x, float y, float w, float h) {
      private Rect {
      }

      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private record Slot(ClickGuiScreen.SlotType type, ClickGuiScreen.Rect rect, Object a, Object b) {
      private Slot {
      }
   }

   private enum SlotType {
      CATEGORY,
      TOGGLE,
      EXPAND,
      BOOL,
      SLIDER,
      MODE,
      MODE_OPTION,
      MULTI,
      MULTI_OPTION,
      COLOR,
      COLOR_PALETTE,
      COLOR_SV,
      COLOR_HUE,
      COLOR_ALPHA,
      BIND,
      SEARCH,
      THEME_PRESET,
      CUSTOM,
      ACCOUNT_FAV,
      ACCOUNT_DEL,
      ACCOUNT_LOGIN,
      ACCOUNT_ADD,
      CONFIG_LOAD,
      CONFIG_SAVE,
      CONFIG_DEL,
      CONFIG_ADD,
      CONFIG_EXPORT,
      APP_COLOR,
      APP_LANGUAGE,
      APP_DEV,
      APP_BLUR,
      APP_DENSITY,
      APP_PERFORMANCE,
      APP_SCALE,
      APP_MOTION,
      EVENT_SERVER_RCT,
      EVENT_REFRESH,
      SWORD_SELECT,
      COSMETIC_SELECT,
      COSMETIC_TAB,
      COSMETIC_CLEAR;
   }
}

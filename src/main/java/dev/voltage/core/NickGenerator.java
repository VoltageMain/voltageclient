package dev.voltage.core;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

public final class NickGenerator {
   private static final String[] CIS_PHRASES = new String[]{
      "ne_nado_dyadya",
      "bez_shansa",
      "ya_chiter",
      "kto_pve",
      "gde_resy",
      "ne_noy",
      "prosto_chel",
      "chel_ti",
      "ya_ustal",
      "mama_ya_v_bane",
      "mama_ya_v_dupe",
      "day_shulker",
      "gde_baza",
      "hochu_domoy",
      "zachem_ya_tut",
      "ya_slabyi",
      "ne_trogay",
      "kupil_donat",
      "slil_set",
      "zabral_resy",
      "chistiy_skill",
      "tvoi_batya",
      "spokoino_bro",
      "bazu_snosyat",
      "bez_paniki",
      "chel_otkis",
      "paday_vniz",
      "sidi_v_bane",
      "ya_novichok",
      "slil_almazku",
      "baza_v_endere",
      "ne_smotri_suda",
      "ti_kto_takoy",
      "dai_resov",
      "byl_patsan",
      "net_slov",
      "odna_zhizn",
      "chisto_na_chine",
      "chill_guy",
      "tvoi_strah",
      "glavniy_gopnik",
      "ded_v_tapkah",
      "lyubitel_piva",
      "pivo_zavr",
      "dva_shulera",
      "skala_dzhonson",
      "sigma_boy",
      "admin_check_plz",
      "ya_ne_chit",
      "day_zhelezku",
      "kto_skidivatsya",
      "ti_kuda_polez",
      "zachem_slilsya",
      "resy_v_lave",
      "chiter_pon",
      "day_almazik",
      "gde_moi_set",
      "ya_v_trape",
      "ne_stuchi",
      "slabyi_chel",
      "chisto_skidka"
   };
   private static final String[] CIS_NAMES = new String[]{
      "temka",
      "vanya",
      "danya",
      "sanya",
      "roma",
      "makson",
      "pashka",
      "danil",
      "artem",
      "vladik",
      "kirik",
      "stepka",
      "miron",
      "ilyukha",
      "egorik",
      "dimas",
      "yarik",
      "glebas",
      "kostyan",
      "slavik",
      "leha",
      "zheka",
      "vovan",
      "timha",
      "andryukha",
      "tolyan",
      "denchik",
      "shket",
      "molodoy",
      "prizrak",
      "volk",
      "medved",
      "bars",
      "kaban",
      "shkiper",
      "vorobey",
      "krot",
      "homyak",
      "karas",
      "borya",
      "stasik",
      "filya",
      "rostik",
      "kolyan",
      "senya",
      "mishka",
      "filipp",
      "artyom",
      "danik",
      "rusik",
      "vladya",
      "pavlik",
      "kostya",
      "maratik",
      "daniil",
      "sashka",
      "stepashka",
      "vanyok",
      "romchik",
      "dimon"
   };
   private static final String[] CIS_PREFIXES = new String[]{
      "sqd_",
      "team_",
      "prod_",
      "fam_",
      "clan_",
      "x_",
      "zx_",
      "iam_",
      "toop_",
      "q_",
      "z_",
      "w_",
      "el_",
      "im_",
      "it_",
      "not_",
      "mr_",
      "dr_",
      "lil_",
      "no_",
      "pure_",
      "just_",
      "real_",
      "its_",
      "xx_",
      "the_",
      "young_",
      "old_",
      "da_",
      "yo_",
      "top_",
      "ez_",
      "my_",
      "oh_",
      "big_",
      "fast_",
      "sad_",
      "evil_",
      "true_",
      "bad_",
      "pro_",
      "super_",
      "ultra_",
      "mega_",
      "vip_",
      "god_",
      "rich_",
      "dark_",
      "dead_",
      "zxc_",
      "1tap_",
      "grim_",
      "toxic_",
      "clean_",
      "deadly_"
   };
   private static final String[] CIS_SUFFIXES = new String[]{
      "_ez",
      "_top",
      "_pvp",
      "_god",
      "_off",
      "_legend",
      "_hvh",
      "_soft",
      "_chit",
      "_toxic",
      "_mode",
      "_noskill",
      "_drain",
      "_flex",
      "_clown",
      "_traper",
      "_griefer",
      "_depressed",
      "_1337",
      "_777",
      "_228",
      "_52",
      "_qq",
      "_qwq",
      "_owu",
      "_ff",
      "_boy",
      "_bro",
      "_dev",
      "_wtf",
      "_xyz",
      "_gg",
      "_kill",
      "_skill",
      "_win",
      "_boss",
      "_king",
      "_zxc",
      "_opium",
      "_dead",
      "_alone",
      "_pain",
      "_ghoul",
      "_aim",
      "_combo",
      "_bypass",
      "_loss",
      "_diff",
      "_pack",
      "_clip",
      "_pack",
      "_666",
      "_999",
      "_official",
      "_traper"
   };
   private static final String[] CIS_MEME_FOOD_OBJECTS = new String[]{
      "pelmen",
      "shaurma",
      "kapusta",
      "bulochka",
      "ogurets",
      "arbuzik",
      "kirpich",
      "baton",
      "nosok",
      "tapok",
      "bublik",
      "cheburek",
      "kotletka",
      "kartoshka",
      "sosiska",
      "pelmeshek",
      "pomidor",
      "pirozshok",
      "ponchik",
      "bananchik",
      "syrnik",
      "bulo4ka",
      "pechenka",
      "kolbasa",
      "varenik",
      "ogur4ik",
      "keksik",
      "chayok",
      "pivko",
      "kofeek",
      "sushik",
      "tortik",
      "blinchik",
      "cheburechek",
      "pelmeshka",
      "bityk",
      "sushinka",
      "bortsch",
      "pirozhok",
      "kislota",
      "topor",
      "lopata",
      "vedro",
      "stakan",
      "butylka"
   };
   private static final String[] ZXC_DRAIN_WORDS = new String[]{
      "cursed",
      "zxcursed",
      "shadowraze",
      "whocares",
      "akumaqqe",
      "sayonara",
      "unblessed",
      "lonely",
      "drain",
      "bladee",
      "percocet",
      "opium",
      "carti",
      "destroy",
      "yeat",
      "twizzy",
      "rickowens",
      "vetements",
      "arcteryx",
      "helpless",
      "lifeless",
      "hopeless",
      "heartless",
      "soulless",
      "insane",
      "psycho",
      "maniac",
      "toxic",
      "depressed",
      "suicidal",
      "sorrow",
      "apathy",
      "agony",
      "paranoia",
      "anxiety",
      "suffering",
      "revenge",
      "hatred",
      "misery",
      "gloom",
      "dethroned",
      "coldheart",
      "deaddrop",
      "astray",
      "hollow",
      "requiem",
      "phantom",
      "fallout",
      "overdose",
      "nemesis"
   };
   private static final String[] PVP_SWEAT_WORDS = new String[]{
      "onetap",
      "reach",
      "recoil",
      "jitter",
      "strafe",
      "combo",
      "w_tap",
      "velocity",
      "desync",
      "tick",
      "matrix",
      "grim",
      "ncp",
      "vulcan",
      "packet",
      "ping",
      "lag",
      "aimbot",
      "trigger",
      "swap",
      "clutch",
      "drop",
      "pack",
      "smoke",
      "fold",
      "clapped",
      "boxed",
      "cracked",
      "beamed",
      "clipped",
      "spacing",
      "tracking",
      "dethroned",
      "flawless",
      "hitbox",
      "macros",
      "autoclick",
      "backtrack",
      "blink",
      "disabler",
      "fastbreak",
      "fastplace",
      "noslow",
      "matrix"
   };
   private static final String[] SEMI_OG_TAGS = new String[]{
      "kxra",
      "vxid",
      "nxva",
      "lxve",
      "sxul",
      "dxwn",
      "fxst",
      "cxld",
      "rxven",
      "pxlse",
      "fxry",
      "flxx",
      "drxp",
      "blxze",
      "spxke",
      "hxvox",
      "txxic",
      "gxst",
      "rxst",
      "clxwn",
      "wyst",
      "crvx",
      "phxntom",
      "glxtch",
      "slxth",
      "drxft",
      "skxll",
      "chxll",
      "frxst",
      "apex",
      "onyx",
      "rift",
      "echo",
      "fade",
      "grim",
      "volt",
      "jinx",
      "dusk",
      "flux",
      "byte",
      "vibe",
      "sync",
      "dash",
      "haze",
      "vein",
      "fang",
      "omen",
      "warp",
      "jolt",
      "bane",
      "zeal",
      "hawk",
      "mist",
      "gale",
      "shade"
   };
   private static final String[] CIS_ADJECTIVES = new String[]{
      "dikiy_",
      "zlaya_",
      "bystryi_",
      "svyatoi_",
      "tot_samyi_",
      "prosto_",
      "chistiy_",
      "staryi_",
      "glavniy_",
      "molodoy_",
      "smelyi_",
      "krutoy_",
      "pervyi_",
      "redkiy_"
   };
   private static final String[] TOXIC_IRONY_TERMS = new String[]{
      "ratio",
      "skill_issue",
      "cope_harder",
      "seethe_more",
      "mad_cuz_bad",
      "sit_down",
      "stay_mad",
      "get_good",
      "ez_clap",
      "clapped_you",
      "hold_this_l",
      "dropped_kid",
      "pack_watch",
      "unlucky_bro",
      "diff_gap",
      "hardstuck",
      "carried_bot",
      "tilted",
      "washed_up",
      "touch_grass",
      "log_off",
      "why_mad",
      "cry_about_it",
      "ez_4_me",
      "free_elo",
      "clown_down",
      "dog_water"
   };

   private NickGenerator() {
   }

   public static String generate(Predicate<String> exists) {
      for (int attempt = 0; attempt < 50; attempt++) {
         String nick = buildCandidate();
         if (nick != null && nick.length() >= 3 && nick.length() <= 16 && nick.matches("^[A-Za-z0-9_]{3,16}$") && (exists == null || !exists.test(nick))) {
            return nick;
         }
      }

      return "chel_" + ThreadLocalRandom.current().nextInt(1000, 9999);
   }

   private static String buildCandidate() {
      ThreadLocalRandom rnd = ThreadLocalRandom.current();
      int category = rnd.nextInt(100);
      if (category < 15) {
         String phrase = CIS_PHRASES[rnd.nextInt(CIS_PHRASES.length)];
         int sub = rnd.nextInt(5);

         return switch (sub) {
            case 0 -> phrase;
            case 1 -> appendNumber(phrase, rnd);
            case 2 -> {
               String comb = (rnd.nextBoolean() ? "x_" : "sqd_") + phrase;
               yield comb.length() <= 16 ? comb : appendNumber(phrase, rnd);
            }
            case 3 -> {
               String comb = phrase + (rnd.nextBoolean() ? "_ez" : "_qq");
               yield comb.length() <= 16 ? comb : phrase;
            }
            default -> appendNumber(phrase, rnd);
         };
      } else if (category < 45) {
         String name = CIS_NAMES[rnd.nextInt(CIS_NAMES.length)];
         if (rnd.nextBoolean()) {
            name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
         }

         int sub = rnd.nextInt(4);

         return switch (sub) {
            case 0 -> {
               String pre = CIS_PREFIXES[rnd.nextInt(CIS_PREFIXES.length)];
               yield appendNumber(pre + name, rnd);
            }
            case 1 -> {
               String suf = CIS_SUFFIXES[rnd.nextInt(CIS_SUFFIXES.length)];
               yield appendNumber(name + suf, rnd);
            }
            case 2 -> {
               String pre = CIS_PREFIXES[rnd.nextInt(CIS_PREFIXES.length)];
               String suf = CIS_SUFFIXES[rnd.nextInt(CIS_SUFFIXES.length)];
               String base = pre + name + suf;
               yield base.length() <= 13 ? appendNumber(base, rnd) : (base.length() <= 16 ? base : pre + name);
            }
            default -> appendNumber(name, rnd);
         };
      } else if (category < 65) {
         String food = CIS_MEME_FOOD_OBJECTS[rnd.nextInt(CIS_MEME_FOOD_OBJECTS.length)];
         int sub = rnd.nextInt(4);

         return switch (sub) {
            case 0 -> {
               String pre = CIS_PREFIXES[rnd.nextInt(CIS_PREFIXES.length)];
               yield appendNumber(pre + food, rnd);
            }
            case 1 -> {
               String suf = CIS_SUFFIXES[rnd.nextInt(CIS_SUFFIXES.length)];
               yield appendNumber(food + suf, rnd);
            }
            case 2 -> {
               String adj = CIS_ADJECTIVES[rnd.nextInt(CIS_ADJECTIVES.length)];
               String comb = adj + food;
               yield comb.length() <= 13 ? appendNumber(comb, rnd) : (comb.length() <= 16 ? comb : appendNumber(food, rnd));
            }
            default -> appendNumber(food, rnd);
         };
      } else if (category < 78) {
         String word = ZXC_DRAIN_WORDS[rnd.nextInt(ZXC_DRAIN_WORDS.length)];
         int sub = rnd.nextInt(3);

         return switch (sub) {
            case 0 -> {
               String pre = rnd.nextBoolean() ? "zxc_" : "x_";
               yield appendNumber(pre + word, rnd);
            }
            case 1 -> {
               String suf = rnd.nextBoolean() ? "_qq" : (rnd.nextBoolean() ? "_drain" : "_opium");
               yield appendNumber(word + suf, rnd);
            }
            default -> appendNumber(word, rnd);
         };
      } else if (category < 90) {
         String sweat = PVP_SWEAT_WORDS[rnd.nextInt(PVP_SWEAT_WORDS.length)];
         int sub = rnd.nextInt(3);

         return switch (sub) {
            case 0 -> {
               String pre = rnd.nextBoolean() ? "1tap_" : (rnd.nextBoolean() ? "x_" : "clean_");
               yield appendNumber(pre + sweat, rnd);
            }
            case 1 -> {
               String suf = rnd.nextBoolean() ? "_god" : (rnd.nextBoolean() ? "_bypass" : "_ez");
               yield appendNumber(sweat + suf, rnd);
            }
            default -> appendNumber(sweat, rnd);
         };
      } else if (rnd.nextBoolean()) {
         String tag = SEMI_OG_TAGS[rnd.nextInt(SEMI_OG_TAGS.length)];
         int sub = rnd.nextInt(3);

         return switch (sub) {
            case 0 -> {
               String pre = CIS_PREFIXES[rnd.nextInt(CIS_PREFIXES.length)];
               yield appendNumber(pre + tag, rnd);
            }
            case 1 -> {
               String suf = rnd.nextBoolean() ? "_qq" : "_ez";
               yield appendNumber(tag + suf, rnd);
            }
            default -> appendNumber(tag, rnd);
         };
      } else {
         String toxic = TOXIC_IRONY_TERMS[rnd.nextInt(TOXIC_IRONY_TERMS.length)];
         int sub = rnd.nextInt(2);

         return switch (sub) {
            case 0 -> appendNumber(toxic, rnd);
            default -> {
               String comb = "im_" + toxic;
               yield comb.length() <= 16 ? comb : appendNumber(toxic, rnd);
            }
         };
      }
   }

   private static String appendNumber(String base, ThreadLocalRandom rnd) {
      if (base == null) {
         return "chel_" + rnd.nextInt(1000, 9999);
      }

      if (base.matches(".*\\d+$")) {
         return base.length() <= 16 ? base : base.substring(0, 16);
      }

      int maxDigits = 16 - base.length() - 1;
      if (maxDigits < 2) {
         return base.length() <= 16 ? base : base.substring(0, 16);
      }

      int roll = rnd.nextInt(200);
      if (roll == 0 && maxDigits >= 3) {
         return base + "_777";
      }

      if (roll == 1 && maxDigits >= 3) {
         return base + "_228";
      }

      if (roll == 2 && maxDigits >= 4) {
         return base + "_1337";
      }

      if (roll == 3 && maxDigits >= 2) {
         return base + "_52";
      }

      int digits = Math.min(maxDigits, rnd.nextInt(2, 6));
      int min = (int)Math.pow(10.0, digits - 1);
      int max = (int)Math.pow(10.0, digits);
      int num = rnd.nextInt(min, max);
      return base + "_" + num;
   }
}

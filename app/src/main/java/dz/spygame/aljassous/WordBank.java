package dz.spygame.aljassous;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Rich built-in offline Algerian Darja word bank with 270+ unique words.
 */
public final class WordBank {

    public static class WordEntry {
        public final String word;
        public final Category trueCategory;

        public WordEntry(String word, Category trueCategory) {
            this.word = word;
            this.trueCategory = trueCategory;
        }
    }

    private static final Map<Category, List<String>> WORDS = new EnumMap<>(Category.class);

    static {
        WORDS.put(Category.FOOD, uniqueList(
                "كسكس", "شخشوخة", "محاجب", "بغرير", "طاجين زيتون",
                "شربة فريك", "بوراك", "رشتة", "قلب اللوز", "زلابية",
                "مقروط", "تريدة", "دوارة", "قرنطيطة", "مطلوع",
                "كسرة", "مسمن", "قريوش", "عصبان", "حميس",
                "لوبيا", "عدس", "طاجين لحلو", "دولمة", "مثوم",
                "بطاطا كوشة", "فريت أومليت", "كسكروط", "طمينة", "تشاراك",
                "بقلاوة", "شاورما", "بيتزا كاري", "فلفل محشي", "خرشف",
                "شكشوكة", "بوزلوف", "مشوي", "صابلي", "بسبوسة",
                "مسفوف", "حريرة", "جاري", "سفنج", "تلبينة",
                "شطيطحة دجاج", "غريبية", "شخشوخة بسكرية", "بركوكس", "رغيدة"
        ));

        WORDS.put(Category.PLACES, uniqueList(
                "القصبة", "مقام الشهيد", "تيبازة", "جيجل", "وهران",
                "قسنطينة", "بجاية", "عنابة", "تلمسان", "غرداية",
                "تمنراست", "الهقار", "الطاسيلي", "جانت", "سكيكدة",
                "مستغانم", "تيزي وزو", "سطيف", "عين الفوارة", "باب الواد",
                "حديقة الحامة", "سيدي فرج", "مغارة بني عاد", "تيمقاد", "جميلة",
                "سانتا كروز", "تاغيت", "بوسعادة", "جرجرة", "الشريعة",
                "ميلة", "سوق أهراس", "الشلف", "البليدة", "باتنة",
                "بسكرة", "ورقلة", "حاسي مسعود", "أدرار", "تيميمون",
                "بني عباس", "عين صالح", "القالة", "تنس", "شرشال",
                "أزفون", "سيدي بلعباس", "برج بوعريريج", "الوادي", "تيارت"
        ));

        WORDS.put(Category.JOBS, uniqueList(
                "طبيب", "ممرض", "أستاذ", "ميكانيكي", "بناء",
                "حلاق", "خباز", "جزار", "شرطي", "دركي",
                "طيار", "شوفور طاكسي", "مبرمج", "مهندس", "محامي",
                "قاضي", "صحفي", "مصور", "طباخ", "صباغ",
                "كهربائي", "بلومبي", "فلاح", "صياد", "بحار",
                "ساعي بريد", "إمام", "نجار", "حداد", "خياط",
                "صيدلي", "طبيب أسنان", "بيطري", "حكم", "مدرب",
                "حارس", "مغني", "ممثل", "رسام", "موظف بنك",
                "كاتب", "مترجم", "بائع", "إطفائي", "غواص",
                "طبال"
        ));

        WORDS.put(Category.ANIMALS, uniqueList(
                "فنك", "جمل", "أسد", "نمر", "فهد",
                "ذئب", "ثعلب", "دلفين", "حوت", "قرش",
                "نسر", "صقر", "بومة", "حمامة", "غراب",
                "بطريق", "زرافة", "فيل", "وحيد القرن", "قرد",
                "غزال", "أرنب", "قنفذ", "سلحفاة", "تمساح",
                "ثعبان", "ضفدع", "حصان", "حمار", "بقرة",
                "كبش", "معزة", "ديك", "كلب", "قط",
                "فأر", "عقرب", "فراشة", "نحلة", "نملة",
                "طاووس", "نعامة", "دب", "كنغر", "ببغاء",
                "ضبع"
        ));

        WORDS.put(Category.HOME, uniqueList(
                "ثلاجة", "تيليفزيون", "غسالة", "كوكوط", "براد أتاي",
                "طاجين", "صالون", "فراش", "مخدة", "بطانية",
                "مكنسة", "سجاد", "طاولة", "كرسي", "مراية",
                "ساعة", "مروحة", "كليماتيزور", "شوفاج", "ميكرووند",
                "فرن", "مقلاة", "مغرفة", "فرشيطة", "سكين",
                "كاس", "صحن", "سينية", "شارجور", "تيليكوموند",
                "مفتاح", "قفل", "ريدو", "شباك", "باب",
                "لمبة", "شمعة", "منشفة", "صابون", "شامبو",
                "مشط", "فرشة أسنان", "دلو", "نشافة", "مكواة",
                "خزانة", "زربية", "كسكاس", "فنجال", "بلاكار"
        ));

        WORDS.put(Category.SPORTS, uniqueList(
                "كرة القدم", "كرة السلة", "كرة اليد", "كرة الطائرة", "سباحة",
                "ملاكمة", "جودو", "كاراتيه", "تنس", "تنس الطاولة",
                "سباق الدراجات", "جري", "قفز عالي", "رفع الأثقال", "شطرنج",
                "بلياردو", "غولف", "تزحلق", "رماية", "فروسية",
                "مصارعة", "تايكوندو", "كيك بوكسينغ", "كرة الريشة", "بولينغ",
                "تجديف", "تسلق الجبال", "كرة الشاطئ", "فوتسال", "ماراتون",
                "رمي الرمح", "رمي القرص", "جمباز", "سكواش", "كريكيت",
                "هوكي", "بادل", "باركور", "سباق السيارات", "رمي الجلة",
                "القفز بالزانة", "غطس"
        ));
    }

    private WordBank() {}

    private static List<String> uniqueList(String... items) {
        LinkedHashSet<String> set = new LinkedHashSet<>(Arrays.asList(items));
        return Collections.unmodifiableList(new ArrayList<>(set));
    }

    public static List<String> getCoreWords(Category category) {
        List<String> list = WORDS.get(category);
        return list == null ? Collections.<String>emptyList() : list;
    }

    public static List<WordEntry> getEntriesForCategory(Category category, List<String> customWords) {
        List<WordEntry> entries = new ArrayList<>();
        if (category == Category.CUSTOM) {
            if (customWords != null) {
                for (String w : customWords) {
                    entries.add(new WordEntry(w, Category.CUSTOM));
                }
            }
            return entries;
        }
        if (category == Category.MIXED) {
            for (Category c : Category.values()) {
                if (c.isCore()) {
                    for (String w : getCoreWords(c)) {
                        entries.add(new WordEntry(w, c));
                    }
                }
            }
            if (customWords != null) {
                for (String w : customWords) {
                    entries.add(new WordEntry(w, Category.CUSTOM));
                }
            }
            return entries;
        }
        for (String w : getCoreWords(category)) {
            entries.add(new WordEntry(w, category));
        }
        return entries;
    }

    public static int getWordCount(Category category, List<String> customWords) {
        if (category == Category.CUSTOM) {
            return customWords == null ? 0 : customWords.size();
        }
        if (category == Category.MIXED) {
            int total = customWords == null ? 0 : customWords.size();
            for (Category c : Category.values()) {
                if (c.isCore()) total += getCoreWords(c).size();
            }
            return total;
        }
        return getCoreWords(category).size();
    }
}

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class MoviePickerTest {

    private Map<String, MoviePicker.Movie> map;
    private TreeMap<String, Set<String>> tree;

    @BeforeEach
    void setUp() {
        map = new HashMap<>();
        tree = new TreeMap<>();
    }

    @Test
    void testHashMapStorageAndLookup() {
        MoviePicker.Movie m = new MoviePicker.Movie(
                "Inception", "Sci-Fi", "Thoughtful / Deep", "Summer Blockbuster", 2010, 9, "Dream heist");
        map.put(m.title.toLowerCase(Locale.ROOT), m);

        assertTrue(map.containsKey("inception"), "Expected lowercase key 'inception'");
        assertNotNull(map.get("inception"));
        assertEquals(2010, map.get("inception").year, "Expected year 2010");
        assertEquals("Inception", map.get("inception").title, "Display title should preserve capitalization");
        assertNull(map.get("nonexistent"), "Expected null for missing movie");
    }

    @Test
    void testKeywordTreePrefixAndPhraseSearch() {
        indexHelper(tree, "Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", "Buddy the elf visits New York");
        indexHelper(tree, "Superbad", "Comedy", "Lighthearted / Laugh", "Summer Blockbuster", "High school best friends");
        indexHelper(tree, "10 Things I Hate About You", "Rom-Com", "Romantic / Cozy", "Any Time of Year", "High school romantic comedy");
        // 1. Prefix search ("christ" -> "christmas")
        Set<String> holidayMatches = prefixSearch(tree, "christ");
        assertEquals(1, holidayMatches.size(), "Prefix search should match 1 movie for 'christ'");
        assertTrue(holidayMatches.contains("elf"), "Prefix search failed for 'christ'");

        // 2. Multi-word phrase search ("high school")
        Set<String> schoolMatches = prefixSearch(tree, "high school");
        assertTrue(schoolMatches.contains("superbad"), "Phrase search should match 'superbad'");
        assertTrue(schoolMatches.contains("10 things i hate about you"), "Phrase search should match '10 things i hate about you'");

        // 3. Missing keyword
        assertTrue(prefixSearch(tree, "vampire").isEmpty(), "Expected empty set for missing keyword");
    }

    @Test
    void testTreeRebuildAfterDeletion() {
        MoviePicker.Movie elf = new MoviePicker.Movie(
                "Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 2003, 8, "Buddy the elf");
        map.put("elf", elf);
        indexHelper(tree, elf.title, elf.genre, elf.mood, elf.seasonTag, elf.notes);

        assertTrue(prefixSearch(tree, "buddy").contains("elf"), "Expected 'elf' before delete");

        // Simulate deletion + rebuildKeywordTree()
        map.remove("elf");
        tree.clear();
        for (MoviePicker.Movie m : map.values()) {
            indexHelper(tree, m.title, m.genre, m.mood, m.seasonTag, m.notes);
        }

        assertTrue(prefixSearch(tree, "buddy").isEmpty(), "Stale keyword remained in TreeMap after delete");
    }

    @Test
    void testSortingAndTieBreakers() {
        List<MoviePicker.Movie> list = new ArrayList<>(List.of(
                new MoviePicker.Movie("Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 2003, 8, ""),
                new MoviePicker.Movie("10 Things", "Rom-Com", "Romantic / Cozy", "Any Time of Year", 1999, 8, ""),
                new MoviePicker.Movie("Home Alone", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 1990, 9, "")
        ));

        list.sort((a, b) -> {
            if (b.rating != a.rating) return Integer.compare(b.rating, a.rating);
            return Integer.compare(b.year, a.year);
        });

        assertEquals("Home Alone", list.get(0).title, "Highest rating (9) should be first");
        assertEquals("Elf", list.get(1).title, "Tie-breaker should pick newer movie (2003 vs 1999)");
        assertEquals("10 Things", list.get(2).title, "Older tied movie should be last");
    }

    @Test
    void testWizardFilteringAndEmptyMatch() {
        List<MoviePicker.Movie> catalog = List.of(
                new MoviePicker.Movie("Elf", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 2003, 8, ""),
                new MoviePicker.Movie("Home Alone", "Comedy", "Lighthearted / Laugh", "Christmas / Holiday", 1990, 9, ""),
                new MoviePicker.Movie("The Conjuring", "Horror", "Thrilling / Scary", "Halloween / Spooky", 2013, 8, "")
        );

        // Valid Christmas Comedy query
        List<MoviePicker.Movie> christmasComedies = filter(catalog, "Lighthearted / Laugh", "Comedy", "Christmas / Holiday", 8);
        assertEquals(2, christmasComedies.size(), "Expected 2 Christmas comedies");
        assertEquals("Home Alone", christmasComedies.get(0).title, "Expected Home Alone as top pick");

        // Impossible Horror + Christmas query
        List<MoviePicker.Movie> none = filter(catalog, "Thrilling / Scary", "Horror", "Christmas / Holiday", 7);
        assertTrue(none.isEmpty(), "Expected 0 matches for Christmas Horror");
    }

    // --- Helpers mirroring MoviePicker's exact logic ---
    private static void indexHelper(TreeMap<String, Set<String>> tree, String title, String... fields) {
        String key = title.toLowerCase(Locale.ROOT);
        addPhrase(tree, title, key);
        for (String f : fields) addPhrase(tree, f, key);
    }

    private static void addPhrase(TreeMap<String, Set<String>> tree, String text, String movieKey) {
        String clean = text.toLowerCase(Locale.ROOT).trim();
        tree.computeIfAbsent(clean, k -> new HashSet<>()).add(movieKey);
        for (String word : clean.split("[^a-z0-9]+")) {
            if (!word.isEmpty()) tree.computeIfAbsent(word, k -> new HashSet<>()).add(movieKey);
        }
    }

    private static Set<String> prefixSearch(TreeMap<String, Set<String>> tree, String query) {
        Set<String> matches = new HashSet<>();
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (Set<String> bucket : tree.subMap(q, true, q + Character.MAX_VALUE, true).values()) {
            matches.addAll(bucket);
        }
        return matches;
    }

    private static List<MoviePicker.Movie> filter(
            List<MoviePicker.Movie> all, String mood, String genre, String season, int minRating) {
        List<MoviePicker.Movie> out = new ArrayList<>();
        for (MoviePicker.Movie m : all) {
            if (!mood.equals("Any Mood") && !m.mood.equalsIgnoreCase(mood)) continue;
            if (!genre.equals("Any Genre") && !m.genre.equalsIgnoreCase(genre)) continue;
            if (!season.equals("Any Time of Year") && !m.seasonTag.equalsIgnoreCase(season)) continue;
            if (m.rating < minRating) continue;
            out.add(m);
        }
        out.sort((a, b) -> b.rating != a.rating ? Integer.compare(b.rating, a.rating) : Integer.compare(b.year, a.year));
        return out;
    }
}
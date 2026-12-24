package dz.spygame.aljassous;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Core game state and rules engine for الجاسوس DZ.
 * Handles non-repeating words per session, 1-2 spies (2 when >= 8 players),
 * non-spy first speaker, secret voting with runoff ties, 4-choice spy guess,
 * and persistent cross-round scores.
 */
public final class GameSession {

    public static class Player {
        public final int id;
        public String name;
        public int score;
        public int lastDelta;

        public Player(int id, String name, int score) {
            this.id = id;
            this.name = name;
            this.score = score;
            this.lastDelta = 0;
        }
    }

    public enum RoundOutcome {
        CITIZENS_WIN_SPY_WRONG_GUESS,
        SPY_WIN_NOT_CAUGHT,
        SPY_WIN_GUESSED_WORD
    }

    private final SecureRandom random = new SecureRandom();
    private final List<Player> players = new ArrayList<>();
    private final Set<String> usedWords = new HashSet<>(); // session-wide non-repeat across categories

    private int roundNumber = 0;
    private Category selectedCategory = Category.FOOD;
    private Category trueWordCategory = Category.FOOD;
    private String secretWord = "";
    private int timerDurationSeconds = 180;

    private final Set<Integer> spyIds = new HashSet<>();
    private int firstSpeakerIndex = 0;
    private final List<Integer> turnOrderIndices = new ArrayList<>();

    // Voting state
    private int currentVoterIndex = 0;
    private final Map<Integer, Integer> votes = new HashMap<>(); // voterId -> targetId
    private List<Integer> runoffCandidateIds = null; // non-null if tie-break vote is active

    // Reveal / Result state
    private Integer accusedPlayerId = null;
    private boolean accusedIsSpy = false;
    private List<String> guessOptions = new ArrayList<>();
    private String spyGuessedWord = null;
    private boolean spyGuessCorrect = false;
    private RoundOutcome outcome = RoundOutcome.CITIZENS_WIN_SPY_WRONG_GUESS;

    public List<Player> getPlayers() {
        return players;
    }

    public int getPlayerCount() {
        return players.size();
    }

    public int getExpectedSpyCount() {
        return players.size() >= 8 ? 2 : 1;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public Category getSelectedCategory() {
        return selectedCategory;
    }

    public Category getTrueWordCategory() {
        return trueWordCategory;
    }

    public String getSecretWord() {
        return secretWord;
    }

    public int getTimerDurationSeconds() {
        return timerDurationSeconds;
    }

    public void setTimerDurationSeconds(int seconds) {
        this.timerDurationSeconds = Math.max(0, seconds);
    }

    public void syncPlayers(List<String> names, boolean resetScores) {
        Map<String, Integer> oldScores = new HashMap<>();
        if (!resetScores) {
            for (Player p : players) {
                oldScores.put(p.name, p.score);
            }
        }
        players.clear();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i).trim();
            int keptScore = oldScores.containsKey(name) ? oldScores.get(name) : 0;
            players.add(new Player(i, name, keptScore));
        }
        if (resetScores) {
            roundNumber = 0;
            usedWords.clear();
        }
    }

    public void resetScores() {
        for (Player p : players) {
            p.score = 0;
            p.lastDelta = 0;
        }
        roundNumber = 0;
    }

    public boolean isSpy(int playerId) {
        return spyIds.contains(playerId);
    }

    public List<Player> getSpies() {
        List<Player> out = new ArrayList<>();
        for (Player p : players) {
            if (spyIds.contains(p.id)) out.add(p);
        }
        return out;
    }

    public List<Player> getOtherSpies(int playerId) {
        List<Player> out = new ArrayList<>();
        for (Player p : players) {
            if (p.id != playerId && spyIds.contains(p.id)) out.add(p);
        }
        return out;
    }

    public Player getPlayerById(int id) {
        for (Player p : players) {
            if (p.id == id) return p;
        }
        return players.isEmpty() ? null : players.get(0);
    }

    public Player getFirstSpeaker() {
        if (players.isEmpty()) return null;
        return players.get(firstSpeakerIndex);
    }

    public List<Player> getSpeakingOrder() {
        List<Player> out = new ArrayList<>();
        for (int idx : turnOrderIndices) {
            if (idx >= 0 && idx < players.size()) {
                out.add(players.get(idx));
            }
        }
        return out;
    }

    /**
     * Starts a new round. Returns true if the word pool had to be reshuffled because all words were used.
     */
    public boolean startRound(Category category, List<String> customWords, int timerSeconds) {
        this.selectedCategory = category;
        this.timerDurationSeconds = Math.max(0, timerSeconds);
        this.roundNumber++;

        for (Player p : players) {
            p.lastDelta = 0;
        }

        // 1. Pick unused word from category
        List<WordBank.WordEntry> allEntries = WordBank.getEntriesForCategory(category, customWords);
        if (allEntries.isEmpty()) {
            // Safe fallback
            allEntries = WordBank.getEntriesForCategory(Category.FOOD, customWords);
            this.selectedCategory = Category.FOOD;
        }

        List<WordBank.WordEntry> unused = new ArrayList<>();
        for (WordBank.WordEntry e : allEntries) {
            if (!usedWords.contains(wordKey(e))) {
                unused.add(e);
            }
        }

        boolean reshuffled = false;
        if (unused.isEmpty()) {
            // Reset only entries belonging to this pool so session feels fresh
            for (WordBank.WordEntry e : allEntries) {
                usedWords.remove(wordKey(e));
            }
            unused.addAll(allEntries);
            reshuffled = true;
        }

        WordBank.WordEntry picked = unused.get(random.nextInt(unused.size()));
        usedWords.add(wordKey(picked));
        this.secretWord = picked.word;
        this.trueWordCategory = picked.trueCategory;

        // 2. Assign spies randomly (2 spies if >= 8 players, else 1)
        spyIds.clear();
        List<Integer> shuffledIds = new ArrayList<>();
        for (Player p : players) shuffledIds.add(p.id);
        Collections.shuffle(shuffledIds, random);
        int spyCount = Math.min(getExpectedSpyCount(), players.size() - 1);
        for (int i = 0; i < spyCount; i++) {
            spyIds.add(shuffledIds.get(i));
        }

        // 3. Pick first speaker who is NOT a spy
        List<Integer> nonSpyIndices = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            if (!spyIds.contains(players.get(i).id)) {
                nonSpyIndices.add(i);
            }
        }
        firstSpeakerIndex = nonSpyIndices.get(random.nextInt(nonSpyIndices.size()));

        turnOrderIndices.clear();
        for (int i = 0; i < players.size(); i++) {
            turnOrderIndices.add((firstSpeakerIndex + i) % players.size());
        }

        // 4. Prepare 4 shuffled guess choices from the SAME true category
        buildGuessOptions(customWords);

        // 5. Reset voting/reveal state
        resetVoting(null);
        accusedPlayerId = null;
        accusedIsSpy = false;
        spyGuessedWord = null;
        spyGuessCorrect = false;
        outcome = RoundOutcome.CITIZENS_WIN_SPY_WRONG_GUESS;

        return reshuffled;
    }

    private String wordKey(WordBank.WordEntry e) {
        return e.trueCategory.id + "::" + e.word;
    }

    private void buildGuessOptions(List<String> customWords) {
        List<WordBank.WordEntry> sameCat = WordBank.getEntriesForCategory(trueWordCategory, customWords);
        List<String> decoys = new ArrayList<>();
        for (WordBank.WordEntry e : sameCat) {
            if (!e.word.equals(secretWord) && !decoys.contains(e.word)) {
                decoys.add(e.word);
            }
        }
        // Fallback if custom category somehow had fewer than 3 decoys
        if (decoys.size() < 3) {
            for (WordBank.WordEntry e : WordBank.getEntriesForCategory(Category.FOOD, customWords)) {
                if (!e.word.equals(secretWord) && !decoys.contains(e.word)) {
                    decoys.add(e.word);
                }
            }
        }
        Collections.shuffle(decoys, random);
        guessOptions = new ArrayList<>();
        guessOptions.add(secretWord);
        for (int i = 0; i < 3 && i < decoys.size(); i++) {
            guessOptions.add(decoys.get(i));
        }
        Collections.shuffle(guessOptions, random);
    }

    public List<String> getGuessOptions() {
        return guessOptions;
    }

    public void resetVoting(List<Integer> runoffIds) {
        currentVoterIndex = 0;
        votes.clear();
        runoffCandidateIds = runoffIds == null ? null : new ArrayList<>(runoffIds);
    }

    public boolean isRunoffActive() {
        return runoffCandidateIds != null && !runoffCandidateIds.isEmpty();
    }

    public Player getCurrentVoter() {
        if (currentVoterIndex < 0 || currentVoterIndex >= players.size()) return null;
        return players.get(currentVoterIndex);
    }

    public int getCurrentVoterPosition() {
        return currentVoterIndex + 1;
    }

    public List<Player> getVoteCandidatesForCurrentVoter() {
        Player voter = getCurrentVoter();
        List<Player> out = new ArrayList<>();
        for (Player p : players) {
            if (voter != null && p.id == voter.id) continue;
            if (isRunoffActive() && !runoffCandidateIds.contains(p.id)) continue;
            out.add(p);
        }
        // In rare case where a tied player is voting in a 2-candidate runoff, allow them to vote for the other tied player (handled above).
        // Safety if list is somehow empty:
        if (out.isEmpty()) {
            for (Player p : players) {
                if (voter == null || p.id != voter.id) out.add(p);
            }
        }
        return out;
    }

    /** Records vote and returns true if all players have voted. */
    public boolean submitVote(int targetPlayerId) {
        Player voter = getCurrentVoter();
        if (voter != null) {
            votes.put(voter.id, targetPlayerId);
        }
        currentVoterIndex++;
        return currentVoterIndex >= players.size();
    }

    /** Direct group-vote shortcut (no individual secret pass). */
    public void submitDirectAccusation(int targetPlayerId) {
        votes.clear();
        for (Player p : players) {
            if (p.id != targetPlayerId) {
                votes.put(p.id, targetPlayerId);
            }
        }
        accusedPlayerId = targetPlayerId;
        accusedIsSpy = spyIds.contains(targetPlayerId);
    }

    public Map<Integer, Integer> getVoteCounts() {
        Map<Integer, Integer> counts = new HashMap<>();
        for (Player p : players) counts.put(p.id, 0);
        for (Integer targetId : votes.values()) {
            if (targetId != null) {
                counts.put(targetId, (counts.containsKey(targetId) ? counts.get(targetId) : 0) + 1);
            }
        }
        return counts;
    }

    /**
     * Checks who received the most votes.
     * Returns a list of player IDs tied for first place (size == 1 means clear winner).
     */
    public List<Integer> getTopVotedIds() {
        Map<Integer, Integer> counts = getVoteCounts();
        int max = -1;
        for (Integer c : counts.values()) {
            if (c > max) max = c;
        }
        List<Integer> top = new ArrayList<>();
        for (Player p : players) {
            int c = counts.containsKey(p.id) ? counts.get(p.id) : 0;
            if (c == max && max > 0) {
                top.add(p.id);
            }
        }
        if (top.isEmpty() && !players.isEmpty()) {
            top.add(players.get(0).id);
        }
        return top;
    }

    public void finalizeAccusation(int playerId) {
        accusedPlayerId = playerId;
        accusedIsSpy = spyIds.contains(playerId);
    }

    public Player getAccusedPlayer() {
        return accusedPlayerId == null ? null : getPlayerById(accusedPlayerId);
    }

    public boolean isAccusedSpy() {
        return accusedIsSpy;
    }

    public String getSpyGuessedWord() {
        return spyGuessedWord;
    }

    public boolean isSpyGuessCorrect() {
        return spyGuessCorrect;
    }

    public RoundOutcome getOutcome() {
        return outcome;
    }

    /** Called when group accuses an innocent player (round ends immediately). */
    public void scoreSpyEscaped() {
        outcome = RoundOutcome.SPY_WIN_NOT_CAUGHT;
        for (Player p : players) {
            if (spyIds.contains(p.id)) {
                p.lastDelta = 2;
                p.score += 2;
            } else {
                p.lastDelta = 0;
            }
        }
    }

    /** Called when caught spy takes their 4-choice last chance guess. */
    public void scoreSpyGuess(String chosenWord) {
        spyGuessedWord = chosenWord;
        spyGuessCorrect = secretWord.equals(chosenWord);
        if (spyGuessCorrect) {
            outcome = RoundOutcome.SPY_WIN_GUESSED_WORD;
            for (Player p : players) {
                if (spyIds.contains(p.id)) {
                    p.lastDelta = (accusedPlayerId != null && p.id == accusedPlayerId) ? 3 : 2;
                    p.score += p.lastDelta;
                } else {
                    p.lastDelta = 0;
                }
            }
        } else {
            outcome = RoundOutcome.CITIZENS_WIN_SPY_WRONG_GUESS;
            for (Player p : players) {
                if (!spyIds.contains(p.id)) {
                    p.lastDelta = 2;
                    p.score += 2;
                } else if (accusedPlayerId != null && p.id != accusedPlayerId) {
                    // Second spy escaped undetected!
                    p.lastDelta = 1;
                    p.score += 1;
                } else {
                    p.lastDelta = 0;
                }
            }
        }
    }

    public List<Player> getPlayersSortedByScore() {
        List<Player> copy = new ArrayList<>(players);
        Collections.sort(copy, new Comparator<Player>() {
            @Override
            public int compare(Player a, Player b) {
                int cmp = Integer.compare(b.score, a.score);
                if (cmp != 0) return cmp;
                return Integer.compare(b.lastDelta, a.lastDelta);
            }
        });
        return copy;
    }

    public List<Player> getPlayersSortedByVotes() {
        final Map<Integer, Integer> counts = getVoteCounts();
        List<Player> copy = new ArrayList<>(players);
        Collections.sort(copy, new Comparator<Player>() {
            @Override
            public int compare(Player a, Player b) {
                int ca = counts.containsKey(a.id) ? counts.get(a.id) : 0;
                int cb = counts.containsKey(b.id) ? counts.get(b.id) : 0;
                return Integer.compare(cb, ca);
            }
        });
        return copy;
    }
}

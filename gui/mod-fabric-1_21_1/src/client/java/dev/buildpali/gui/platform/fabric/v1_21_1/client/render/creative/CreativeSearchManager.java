package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * 크리에이티브 검색 관리 클래스
 *
 * 책임:
 * - 검색 쿼리 관리
 * - 검색 결과 캐싱
 * - 아이템 검색 로직
 */
public class CreativeSearchManager {

    private final CreativeCategoryManager categoryManager;
    private String searchQuery = "";
    private boolean isSearching = false;
    private List<ItemStack> cachedSearchResults = new ArrayList<>();

    public CreativeSearchManager(CreativeCategoryManager categoryManager) {
        this.categoryManager = categoryManager;
    }

    /**
     * 검색 모드 활성화
     */
    public void startSearching() {
        isSearching = true;
    }

    /**
     * 검색 모드 비활성화
     */
    public void stopSearching() {
        isSearching = false;
        searchQuery = "";
        cachedSearchResults.clear();
    }

    /**
     * 검색 중인지 확인
     */
    public boolean isSearching() {
        return isSearching;
    }

    /**
     * 검색 쿼리 반환
     */
    public String getSearchQuery() {
        return searchQuery;
    }

    /**
     * 검색 쿼리 설정
     */
    public void setSearchQuery(String query) {
        this.searchQuery = query == null ? "" : query.toLowerCase();
        this.isSearching = !this.searchQuery.isEmpty();
        updateSearchResults();
    }

    /**
     * 검색 문자 추가
     */
    public void addCharacter(String character) {
        if (!isSearching) return;
        searchQuery += character;
        updateSearchResults();
    }

    /**
     * Backspace 처리
     */
    public void handleBackspace() {
        if (!isSearching || searchQuery.isEmpty()) return;
        searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
        updateSearchResults();
    }

    /**
     * 검색 결과 반환
     */
    public List<ItemStack> getSearchResults() {
        return cachedSearchResults;
    }

    private static final char[] CHOSEONG = {
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ', 'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    };

    private static String getChoseong(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0xAC00 && c <= 0xD7A3) {
                int index = (c - 0xAC00) / 28 / 21;
                sb.append(CHOSEONG[index]);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 검색 결과 업데이트
     */
    private void updateSearchResults() {
        cachedSearchResults.clear();

        if (searchQuery.isEmpty()) {
            return;
        }

        String lowerQuery = searchQuery.toLowerCase();
        String queryNoSpace = lowerQuery.replace(" ", "");
        List<ItemStack> sourceItems = categoryManager.getFilteredItems();

        for (ItemStack stack : sourceItems) {
            String itemName = stack.getName().getString().toLowerCase();
            String itemNameNoSpace = itemName.replace(" ", "");
            String choseongName = getChoseong(itemName);
            String choseongNoSpace = choseongName.replace(" ", "");

            if (itemName.contains(lowerQuery) || 
                itemNameNoSpace.contains(queryNoSpace) || 
                choseongName.contains(lowerQuery) || 
                choseongNoSpace.contains(queryNoSpace)) {
                cachedSearchResults.add(stack.copy());
            }
        }
    }

    /**
     * 검색 초기화
     */
    public void clear() {
        searchQuery = "";
        isSearching = false;
        cachedSearchResults.clear();
    }
}


package com.syllect.intelligence.acquisition.search;

import java.util.List;

public interface SearchProvider {

    String id();

    List<SearchResult> search(String query, int limit);
}

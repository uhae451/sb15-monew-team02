package com.sprint.mission.sb15monewteam02.bookmark.dto;

import java.util.List;

public record BookmarkResponse(
    List<SavedArticleResponse> articles,
    List<BookmarkFolderResponse> folders) {}

package com.ankit.joblens.applicationagent;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

public class CoverLetterRepository {
  private final NamedParameterJdbcTemplate jdbc;

  public CoverLetterRepository(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Long profileVersionId(UUID workspaceId, long candidateProfileId) {
    List<Long> rows =
        jdbc.query(
            """
            SELECT profile_version_id
            FROM workspace_candidate_profile
            WHERE workspace_id=:workspaceId AND candidate_profile_id=:candidateProfileId
              AND profile_version_id IS NOT NULL
            """,
            Map.of("workspaceId", workspaceId, "candidateProfileId", candidateProfileId),
            (resultSet, row) -> resultSet.getLong(1));
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public boolean reserve(
      UUID id,
      UUID workspaceId,
      long candidateProfileId,
      String cacheKey,
      String sourceUrl,
      String pageTitle,
      String jobTextHash,
      String model,
      String promptVersion) {
    MapSqlParameterSource parameters =
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("workspaceId", workspaceId)
            .addValue("candidateProfileId", candidateProfileId)
            .addValue("cacheKey", cacheKey)
            .addValue("sourceUrl", sourceUrl)
            .addValue("pageTitle", pageTitle)
            .addValue("jobTextHash", jobTextHash)
            .addValue("model", model)
            .addValue("promptVersion", promptVersion);
    return jdbc.update(
            """
            INSERT INTO application_cover_letter(
                id, workspace_id, candidate_profile_id, profile_version_id, cache_key, status,
                source_url, page_title, job_text_hash, model_id, prompt_version)
            SELECT :id, owner.workspace_id, owner.candidate_profile_id, owner.profile_version_id,
                   :cacheKey, 'GENERATING', :sourceUrl, :pageTitle, :jobTextHash, :model,
                   :promptVersion
            FROM workspace_candidate_profile owner
            WHERE owner.workspace_id=:workspaceId
              AND owner.candidate_profile_id=:candidateProfileId
              AND owner.profile_version_id IS NOT NULL
            ON CONFLICT (workspace_id, cache_key) DO NOTHING
            """,
            parameters)
        == 1;
  }

  public boolean reclaim(UUID id, UUID workspaceId) {
    return jdbc.update(
            """
            UPDATE application_cover_letter
            SET status='GENERATING', failure_code=NULL, content_json=NULL,
                input_tokens=NULL, output_tokens=NULL, updated_at=CURRENT_TIMESTAMP
            WHERE id=:id AND workspace_id=:workspaceId
              AND (status='FAILED'
                   OR (status='GENERATING'
                       AND updated_at < CURRENT_TIMESTAMP - INTERVAL '2 minutes'))
            """,
            Map.of("id", id, "workspaceId", workspaceId))
        == 1;
  }

  public void complete(UUID id, UUID workspaceId, GeneratedCoverLetter draft, String contentJson) {
    MapSqlParameterSource parameters =
        new MapSqlParameterSource()
            .addValue("id", id)
            .addValue("workspaceId", workspaceId)
            .addValue("contentJson", contentJson)
            .addValue("inputTokens", draft.inputTokens())
            .addValue("outputTokens", draft.outputTokens());
    int updated =
        jdbc.update(
            """
            UPDATE application_cover_letter
            SET status='READY', content_json=CAST(:contentJson AS JSONB),
                input_tokens=:inputTokens, output_tokens=:outputTokens,
                failure_code=NULL, updated_at=CURRENT_TIMESTAMP
            WHERE id=:id AND workspace_id=:workspaceId AND status='GENERATING'
            """,
            parameters);
    if (updated != 1) {
      throw new IllegalStateException("Cover-letter reservation was not active");
    }
  }

  public void fail(UUID id, UUID workspaceId, String failureCode) {
    jdbc.update(
        """
        UPDATE application_cover_letter
        SET status='FAILED', content_json=NULL, failure_code=:failureCode,
            updated_at=CURRENT_TIMESTAMP
        WHERE id=:id AND workspace_id=:workspaceId AND status='GENERATING'
        """,
        Map.of("id", id, "workspaceId", workspaceId, "failureCode", failureCode));
  }

  public StoredCoverLetter findByCache(UUID workspaceId, String cacheKey) {
    List<StoredCoverLetter> rows =
        jdbc.query(
            select() + " WHERE workspace_id=:workspaceId AND cache_key=:cacheKey",
            Map.of("workspaceId", workspaceId, "cacheKey", cacheKey),
            CoverLetterRepository::row);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public StoredCoverLetter findById(UUID workspaceId, UUID id) {
    List<StoredCoverLetter> rows =
        jdbc.query(
            select() + " WHERE workspace_id=:workspaceId AND id=:id",
            Map.of("workspaceId", workspaceId, "id", id),
            CoverLetterRepository::row);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  private static String select() {
    return """
        SELECT id, workspace_id, candidate_profile_id, profile_version_id, cache_key, status,
               source_url, page_title, job_text_hash, content_json::text AS content_json,
               model_id, prompt_version, input_tokens, output_tokens, failure_code
        FROM application_cover_letter
        """;
  }

  private static StoredCoverLetter row(ResultSet resultSet, int row) throws SQLException {
    return new StoredCoverLetter(
        resultSet.getObject("id", UUID.class),
        resultSet.getObject("workspace_id", UUID.class),
        resultSet.getLong("candidate_profile_id"),
        resultSet.getLong("profile_version_id"),
        resultSet.getString("cache_key"),
        resultSet.getString("status"),
        resultSet.getString("source_url"),
        resultSet.getString("page_title"),
        resultSet.getString("job_text_hash"),
        resultSet.getString("content_json"),
        resultSet.getString("model_id"),
        resultSet.getString("prompt_version"),
        nullableInteger(resultSet, "input_tokens"),
        nullableInteger(resultSet, "output_tokens"),
        resultSet.getString("failure_code"));
  }

  private static Integer nullableInteger(ResultSet resultSet, String column) throws SQLException {
    int value = resultSet.getInt(column);
    return resultSet.wasNull() ? null : value;
  }

  public record StoredCoverLetter(
      UUID id,
      UUID workspaceId,
      long candidateProfileId,
      long profileVersionId,
      String cacheKey,
      String status,
      String sourceUrl,
      String pageTitle,
      String jobTextHash,
      String contentJson,
      String model,
      String promptVersion,
      Integer inputTokens,
      Integer outputTokens,
      String failureCode) {}
}

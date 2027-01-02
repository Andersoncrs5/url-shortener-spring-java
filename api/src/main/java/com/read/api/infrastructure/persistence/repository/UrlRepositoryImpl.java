package com.read.api.infrastructure.persistence.repository;

import com.read.api.domain.event.UrlClickedEvent;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.bson.Document;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.List;
import com.read.api.api.dto.url.UrlFilter;
import com.read.api.domain.model.UrlModel;
import com.read.api.domain.repository.UrlRepository;
import com.read.api.infrastructure.persistence.base.BaseRepositoryImpl;
import com.read.api.infrastructure.persistence.entity.UrlEntity;
import com.read.api.infrastructure.persistence.mapper.UrlMapperRepository;
import com.read.api.infrastructure.persistence.mongo.MongoUrlRepository;
import com.read.api.infrastructure.persistence.shared.MongoRetryTranslation;
import com.read.api.infrastructure.persistence.utils.QueryUtils;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlRepositoryImpl
        extends BaseRepositoryImpl<UrlModel, UrlEntity, Long>
        implements UrlRepository {

    private static final List<String> NULLABLE_FIELDS = List.of(
            "description", "faviconUrl", "title", "domain", "passwordHash", "deletedAt", "expiresAt"
    );

    MongoUrlRepository repository;
    UrlMapperRepository mapper;

    public UrlRepositoryImpl(
            MongoTemplate template,
            UrlMapperRepository mapper,
            MongoUrlRepository repository,
            MongoRetryTranslation retryTranslator
    ) {
        super(template, retryTranslator);
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @Retry(name = "database")
    public UrlModel save(UrlModel url) {
        return retryTranslator.execute(() -> {
            Document document = new Document();
            template.getConverter().write(mapper.toEntity(url), document);

            document.remove("_id");
            Object metric = document.remove("metric");
            Object tags = document.remove("tags");

            Update update = new Update();
            document.forEach(update::set);

            NULLABLE_FIELDS.stream()
                    .filter(field -> !document.containsKey(field))
                    .forEach(update::unset);

            // Metrics and tags have their own atomic updates, a CDC update can not overwrite them
            update.setOnInsert("metric", metric);
            update.setOnInsert("tags", tags);

            UrlEntity saved = template.findAndModify(
                    byId(url.getId()),
                    update,
                    FindAndModifyOptions.options().upsert(true).returnNew(true),
                    UrlEntity.class
            );

            return mapper.toModel(saved);
        });
    }

    @Override
    @Retry(name = "database")
    public UrlModel insert(UrlModel url) {
        return retryTranslator.execute(() -> mapper.toModel(
                repository.insert(mapper.toEntity(url))
        ));
    }

    @Override
    @Retry(name = "database")
    public Optional<UrlModel> findById(Long id) {
        return retryTranslator.execute(() -> repository.findById(id).map(mapper::toModel));
    }

    @Override
    @Retry(name = "database")
    public Page<UrlModel> findAll(UrlFilter filter, Pageable pageable) {
        return retryTranslator.execute(() -> {
            Query query = new Query();

            applyBaseFilter(query, filter);

            QueryUtils.addEquals(query, "userId", filter.getUserId());
            QueryUtils.addEquals(query, "shortCode", filter.getShortCode());
            QueryUtils.addLike(query, "description", filter.getDescription());
            QueryUtils.addLike(query, "faviconUrl", filter.getFaviconUrl());
            QueryUtils.addLike(query, "originalUrl", filter.getOriginalUrl());
            QueryUtils.addLike(query, "title", filter.getTitle());
            QueryUtils.addLike(query, "domain", filter.getDomain());

            QueryUtils.addEquals(query, "status", filter.getStatus());
            QueryUtils.addEquals(query, "accessType", filter.getAccessType());
            QueryUtils.addEquals(query, "customAlias", filter.getCustomAlias());

            QueryUtils.addRange(query, "deletedAt", filter.getDeletedAtMin(), filter.getDeletedAtMax());
            QueryUtils.addRange(query, "expiresAt", filter.getExpiresAtMin(), filter.getExpiresAtMax());
            QueryUtils.addRange(query, "lastAccessAt", filter.getLastAccessAtMin(), filter.getLastAccessAtMax());

            if (filter.getTags() != null && !filter.getTags().isEmpty()) {
                if (filter.isMatchAllTags()) {
                    query.addCriteria(Criteria.where("tags").all(filter.getTags()));
                } else {
                    query.addCriteria(Criteria.where("tags").in(filter.getTags()));
                }
            }

            return toPage(query, pageable);
        });
    }

    @Override
    protected Class<UrlEntity> entityClass() {
        return UrlEntity.class;
    }

    @Override
    protected UrlEntity toEntity(UrlModel urlModel) {
        return mapper.toEntity(urlModel);
    }

    @Override
    protected UrlModel toModel(UrlEntity urlEntity) {
        return mapper.toModel(urlEntity);
    }

    @Override
    @Retry(name = "database")
    public Optional<UrlModel> findByShortCode(String code) {
        return retryTranslator.execute(() -> repository.findByShortCode(code).map(this::toModel));
    }

    @Override
    @Retry(name = "database")
    public List<Long> findIdsByUserId(Long userId) {
        return retryTranslator.execute(() -> {
            Query query = Query.query(Criteria.where("userId").is(userId));
            query.fields().include("_id");

            return template.find(query, UrlEntity.class)
                    .stream()
                    .map(UrlEntity::getId)
                    .toList();
        });
    }

    @Override
    @Retry(name = "database")
    public boolean addTag(Long id, String tag) {
        return retryTranslator.execute(() -> {
            Query query = byId(id).addCriteria(Criteria.where("tags").ne(tag));
            Update update = new Update().addToSet("tags", tag).inc("metric.tagCount", 1);

            return template.updateFirst(query, update, UrlEntity.class).getModifiedCount() > 0;
        });
    }

    @Override
    @Retry(name = "database")
    public boolean removeTag(Long id, String tag) {
        return retryTranslator.execute(() -> {
            Query query = byId(id).addCriteria(Criteria.where("tags").is(tag));
            Update update = new Update().pull("tags", tag).inc("metric.tagCount", -1);

            return template.updateFirst(query, update, UrlEntity.class).getModifiedCount() > 0;
        });
    }

    @Override
    @Retry(name = "database")
    public void incrementAccessRuleCount(Long id, int delta) {
        incrementCounter(id, "metric.accessRuleCount", delta);
    }

    @Override
    @Retry(name = "database")
    public void incrementRedirectRuleCount(Long id, int delta) {
        incrementCounter(id, "metric.redirectRuleCount", delta);
    }

    @Override
    public boolean registerLimitedRedirect(Long id, long maxRedirects) {
        return retryTranslator.execute(() -> {
            Query query = byId(id).addCriteria(new Criteria().orOperator(
                    Criteria.where("metric.redirects").exists(false),
                    Criteria.where("metric.redirects").lt(maxRedirects)
            ));

            return template.updateFirst(
                    query,
                    new Update().inc("metric.redirects", 1),
                    UrlEntity.class
            ).getModifiedCount() > 0;
        });
    }

    @Override
    public void registerClick(UrlClickedEvent event) {
        retryTranslator.execute(() -> {
            Update update = new Update().inc("metric.totalViews", 1);

            if (event.blockedBy() != null) {
                update.inc("metric.totalBlocked", 1);
                update.inc("metric.blockedByRule." + event.blockedBy().name(), 1);
            } else {
                update.max("lastAccessAt", LocalDateTime.ofInstant(event.clickedAt(), ZoneId.systemDefault()));

                if (!event.redirectCounted()) update.inc("metric.redirects", 1);
                if (event.browser() != null) update.inc("metric.browsers." + event.browser().name(), 1);
                if (event.os() != null) update.inc("metric.operatingSystems." + event.os().name(), 1);
                if (event.continent() != null) update.inc("metric.continents." + event.continent().name(), 1);
            }

            return template.updateFirst(byId(event.urlId()), update, UrlEntity.class);
        });
    }

    private void incrementCounter(Long id, String field, int delta) {
        retryTranslator.execute(() -> {
            Query query = byId(id);

            if (delta < 0) query.addCriteria(Criteria.where(field).gte(-delta));

            return template.updateFirst(query, new Update().inc(field, delta), UrlEntity.class);
        });
    }

    private Query byId(Long id) {
        return Query.query(Criteria.where("_id").is(id));
    }
}

package com.read.api.infrastructure.persistence.repository;

import com.read.api.domain.enums.UrlAccessRuleTypeEnum;
import com.read.api.domain.redirect.Visitor;
import java.time.LocalDateTime;
import java.util.Set;
import org.springframework.data.mongodb.core.query.Update;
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
        return retryTranslator.execute(() -> mapper.toModel(
                repository.save(mapper.toEntity(url))
        ));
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
            QueryUtils.addIn(query, "status", filter.getStatuses());
            QueryUtils.addSearch(query, filter.getSearch(), "title", "description", "originalUrl", "domain", "shortCode");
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

    /** O que só existe do lado de leitura. */
    @Override
    protected Set<String> localFields() {
        return Set.of("tags", "metric", "lastAccessAt");
    }

    @Override
    @Retry(name = "database")
    public Optional<String> findShortCodeById(Long id) {
        return retryTranslator.execute(() -> {
            Query query = byId(id);
            query.fields().include("shortCode");
            return Optional.ofNullable(template.findOne(query, UrlEntity.class)).map(UrlEntity::getShortCode);
        });
    }

    @Override
    @Retry(name = "database")
    public boolean registerRedirect(Long urlId, Visitor visitor, Long maxClicks) {
        return retryTranslator.execute(() -> {
            Query query = byId(urlId);
            if (maxClicks != null) query.addCriteria(new Criteria().orOperator(
                    Criteria.where("metric.redirects").exists(false),
                    Criteria.where("metric.redirects").lt(maxClicks)));

            Update update = new Update()
                    .set("lastAccessAt", LocalDateTime.now())
                    .inc("metric.totalViews", 1)
                    .inc("metric.redirects", 1);
            if (visitor.browser() != null) update.inc("metric.browsers." + visitor.browser(), 1);
            if (visitor.os() != null) update.inc("metric.operatingSystems." + visitor.os(), 1);
            if (visitor.continent() != null) update.inc("metric.continents." + visitor.continent(), 1);

            boolean counted = template.updateFirst(query, update, UrlEntity.class).getMatchedCount() == 1;
            return counted || maxClicks == null;
        });
    }

    @Override
    @Retry(name = "database")
    public void registerBlock(Long urlId, UrlAccessRuleTypeEnum rule) {
        Update update = new Update().inc("metric.totalViews", 1).inc("metric.totalBlocked", 1);
        if (rule != null) update.inc("metric.blockedByRule." + rule, 1);
        update(byId(urlId), update);
    }

    @Override
    @Retry(name = "database")
    public void addTag(Long urlId, String tag) {
        upsert(urlId, new Update().addToSet("tags", tag));
    }

    @Override
    @Retry(name = "database")
    public void removeTag(Long urlId, String tag) {
        update(byId(urlId), new Update().pull("tags", tag));
    }

    @Override
    @Retry(name = "database")
    public void renameTag(Long userId, String from, String to) {
        Query query = Query.query(Criteria.where("userId").is(userId).and("tags").is(from));
        update(query, new Update().set("tags.$", to));
    }

    @Override
    @Retry(name = "database")
    public void dropTag(Long userId, String tag) {
        update(Query.query(Criteria.where("userId").is(userId).and("tags").is(tag)), new Update().pull("tags", tag));
    }

    @Override
    @Retry(name = "database")
    public void updateAccessRuleCount(Long urlId, long count) {
        update(byId(urlId), new Update().set("metric.accessRuleCount", count));
    }

    @Override
    @Retry(name = "database")
    public void updateRedirectRuleCount(Long urlId, long count) {
        update(byId(urlId), new Update().set("metric.redirectRuleCount", count));
    }

    private void update(Query query, Update update) {
        retryTranslator.execute(() -> { template.updateMulti(query, update, UrlEntity.class); });
    }

    private void upsert(Long urlId, Update update) {
        retryTranslator.execute(() -> { template.upsert(byId(urlId), update, UrlEntity.class); });
    }

    private static Query byId(Long id) {
        return Query.query(Criteria.where("_id").is(id));
    }
}

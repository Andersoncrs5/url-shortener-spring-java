package com.read.api.infrastructure.persistence.repository;

import com.read.api.domain.enums.DeviceTypeEnum;
import com.read.api.domain.event.UrlClickedEvent;
import com.read.api.domain.model.UrlAnalyticsModel;
import com.read.api.domain.model.UrlAnalyticsModel.HourlyClicks;
import com.read.api.domain.repository.UrlClickStatRepository;
import com.read.api.infrastructure.persistence.entity.UrlClickStatEntity;
import com.read.api.infrastructure.persistence.shared.MongoRetryTranslation;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlClickStatRepositoryImpl implements UrlClickStatRepository {

    private static final String UNKNOWN = "UNKNOWN";
    private static final String DIRECT = "DIRECT";
    private static final int TOP_LIMIT = 50;

    MongoTemplate template;
    MongoRetryTranslation retryTranslator;

    @Override
    public void register(UrlClickedEvent event) {
        retryTranslator.execute(() -> {
            Query query = Query.query(
                    Criteria.where("urlId").is(event.urlId())
                            .and("hour").is(event.clickedAt().truncatedTo(ChronoUnit.HOURS))
                            .and("countryCode").is(event.countryCode() == null ? UNKNOWN : event.countryCode())
                            .and("device").is(event.device() == null ? DeviceTypeEnum.OTHER : event.device())
                            .and("referrer").is(event.referrer() == null ? DIRECT : event.referrer())
            );

            return template.upsert(query, new Update().inc("clicks", 1), UrlClickStatEntity.class);
        });
    }

    @Override
    @Retry(name = "database")
    public UrlAnalyticsModel summarize(Long urlId, Instant from, Instant to) {
        return retryTranslator.execute(() -> {
            Criteria criteria = Criteria.where("urlId").is(urlId).and("hour").gte(from).lt(to);

            List<HourlyClicks> byHour = template.aggregate(
                            Aggregation.newAggregation(
                                    Aggregation.match(criteria),
                                    Aggregation.group("hour").sum("clicks").as("clicks"),
                                    Aggregation.sort(Sort.by("_id"))
                            ),
                            UrlClickStatEntity.class,
                            Document.class
                    )
                    .getMappedResults()
                    .stream()
                    .map(row -> new HourlyClicks(
                            row.get("_id", Date.class).toInstant(),
                            row.get("clicks", Number.class).longValue()
                    ))
                    .toList();

            return new UrlAnalyticsModel(
                    byHour.stream().mapToLong(HourlyClicks::clicks).sum(),
                    byHour,
                    groupBy("countryCode", criteria),
                    groupBy("device", criteria),
                    groupBy("referrer", criteria)
            );
        });
    }

    private Map<String, Long> groupBy(String field, Criteria criteria) {
        Map<String, Long> clicks = new LinkedHashMap<>();

        template.aggregate(
                Aggregation.newAggregation(
                        Aggregation.match(criteria),
                        Aggregation.group(field).sum("clicks").as("clicks"),
                        Aggregation.sort(Sort.by(Sort.Order.desc("clicks"), Sort.Order.asc("_id"))),
                        Aggregation.limit(TOP_LIMIT)
                ),
                UrlClickStatEntity.class,
                Document.class
        ).forEach(row -> clicks.put(
                String.valueOf(row.get("_id")),
                row.get("clicks", Number.class).longValue()
        ));

        return clicks;
    }
}

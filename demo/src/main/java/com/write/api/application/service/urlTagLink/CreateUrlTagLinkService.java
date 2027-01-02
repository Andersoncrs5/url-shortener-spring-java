package com.write.api.application.service.urlTagLink;

import com.write.api.ports.in.permission.CheckUrlPermissionUseCase;
import com.write.api.application.dto.urlTagLink.CreateUrlTagLinkDTO;
import com.write.api.application.mapper.urlTagLink.CreateUrlTagLinkMapper;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.core.domain.exception.InternalServerErrorException;
import com.write.api.core.domain.model.UrlTagLinkModel;
import com.write.api.ports.in.urlTagLink.CreateUrlTagLinkUseCase;
import com.write.api.ports.out.repository.IUrlTagLinkRepository;
import com.write.api.shared.db.DatabaseConstraintHandler;
import com.write.api.shared.tx.ResultTransaction;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CreateUrlTagLinkService implements CreateUrlTagLinkUseCase {

    CreateUrlTagLinkMapper mapper;
    IUrlTagLinkRepository repository;
    CheckUrlPermissionUseCase urlPermission;

    @Override
    @ResultTransaction
    @TrackExecutionTime("url.tag.link.create")
    public Result<UrlTagLinkModel> execute(CreateUrlTagLinkDTO dto, Long userId) {
        Result<Void> permission = urlPermission.execute(dto.urlId(), userId);
        if (permission.isFailure()) return Result.failure(permission.getErrors(), permission.getStatusCode());

        UrlTagLinkModel link = mapper.toModel(dto);
        link.setCreatedBy(userId);

        int check = repository.countByUrlId(dto.urlId());

        if (check >= 20) {
            return  Result.failure("Limit of 20 per url", 409);
        }

        try {
            UrlTagLinkModel saved = repository.insert(link);

            return Result.success(saved, 201);
        } catch (DataIntegrityViolationException e) {
            String message = e.getMostSpecificCause().getMessage();

            if (message == null) {
                return DatabaseConstraintHandler.handle(e);
            }

            if (message.contains("uk_url_tag_links_unique")) {
                return  Result.failure(
                        "Tag already present in url",
                        409
                );
            }

            if (message.contains("fk_url_tag_links_url")) {
                return Result.failure(
                        "Url not found",
                        404
                );
            }

            if (message.contains("fk_url_tag_links_tag")) {
                return Result.failure(
                        "Tag not found",
                        404
                );
            }

            if (message.contains("fk_url_tag_links_created_by")) {
                return Result.failure(
                        "User not found",
                        404
                );
            }

            return DatabaseConstraintHandler.handle(e);
        } catch (Exception e) {
            throw new InternalServerErrorException(
                    e.getMessage()
            );
        }

    }

}

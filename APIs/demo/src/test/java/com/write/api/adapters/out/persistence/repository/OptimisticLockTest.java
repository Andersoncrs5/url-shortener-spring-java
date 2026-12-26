package com.write.api.adapters.out.persistence.repository;

import com.write.api.adapters.in.web.controller.BaseControllerTest;
import com.write.api.core.domain.exception.ConcurrentUpdateException;
import com.write.api.ports.out.repository.IUrlRepository;
import com.write.api.ports.out.repository.IUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.*;

class OptimisticLockTest extends BaseControllerTest {

    @Autowired IUrlRepository urls;
    @Autowired IUserRepository users;

    @Test
    void shouldRejectStaleUrl() throws Exception {
        Long id = helper.createUrl(helper.createNewUser(), null).id();
        var first = urls.findById(id).orElseThrow();
        var second = urls.findById(id).orElseThrow();
        first.setTitle("first");
        urls.save(first);
        second.setTitle("second");

        assertThatThrownBy(() -> urls.save(second)).isInstanceOf(ConcurrentUpdateException.class);
        assertThat(urls.findById(id).orElseThrow().getTitle()).isEqualTo("first");
        assertThatCode(() -> urls.save(first)).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectStaleUser() {
        Long id = helper.createNewUser().tokens().user().id();
        var first = users.findById(id).orElseThrow();
        var second = users.findById(id).orElseThrow();
        users.save(first);

        assertThatThrownBy(() -> users.save(second)).isInstanceOf(ConcurrentUpdateException.class);
    }
}

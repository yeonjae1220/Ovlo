package me.yeonjae.ovlo.adapter.in.web;

import me.yeonjae.ovlo.application.dto.command.SubscribeBoardCommand;
import me.yeonjae.ovlo.application.port.in.board.CreateBoardUseCase;
import me.yeonjae.ovlo.application.port.in.board.GetBoardQuery;
import me.yeonjae.ovlo.application.port.in.board.SearchBoardQuery;
import me.yeonjae.ovlo.application.port.in.board.SubscribeBoardUseCase;
import me.yeonjae.ovlo.application.port.in.board.UnsubscribeBoardUseCase;
import me.yeonjae.ovlo.application.port.in.post.GetPostQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BoardApiControllerSubscribeTest {

    private final SubscribeBoardUseCase subscribeBoardUseCase = mock(SubscribeBoardUseCase.class);
    private final BoardApiController controller = new BoardApiController(
            mock(CreateBoardUseCase.class), mock(GetBoardQuery.class), mock(SearchBoardQuery.class),
            subscribeBoardUseCase, mock(UnsubscribeBoardUseCase.class), mock(GetPostQuery.class));

    @Test
    @DisplayName("게시판 구독은 구독 리소스를 만들므로 201 Created 를 돌려준다")
    void subscribeReturnsCreated() {
        ResponseEntity<Void> response = controller.subscribe(7L, 3L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(subscribeBoardUseCase).subscribe(new SubscribeBoardCommand(7L, 3L));
    }
}

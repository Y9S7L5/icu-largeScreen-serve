package com.jiangbei.icu.board.web;

import com.jiangbei.icu.board.dto.BoardResponse;
import com.jiangbei.icu.board.dto.ManualData;
import com.jiangbei.icu.board.service.BoardService;
import com.jiangbei.icu.board.service.ManualDataService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 看板数据接口。
 */
@RestController
@RequestMapping("/api/board")
public class BoardController {

    private final BoardService boardService;
    private final ManualDataService manualDataService;

    public BoardController(BoardService boardService, ManualDataService manualDataService) {
        this.boardService = boardService;
        this.manualDataService = manualDataService;
    }

    /** 看板全量数据 */
    @GetMapping
    public BoardResponse board() {
        return boardService.build();
    }

    /** 手工录入数据（手术人数、备注、电话、值班医生等） */
    @GetMapping("/manual")
    public ManualData manual() {
        return manualDataService.get();
    }

    /** 保存手工录入数据，之后一直展示修改后的值 */
    @PostMapping("/manual")
    public ManualData saveManual(@RequestBody ManualData data) {
        return manualDataService.save(data);
    }
}

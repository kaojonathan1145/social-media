package com.socialmedia.business.service;

import com.socialmedia.common.exception.BusinessException;
import com.socialmedia.common.exception.ErrorCode;
import com.socialmedia.common.security.AuthenticatedUser;
import com.socialmedia.data.model.Post;
import com.socialmedia.data.repository.PostRepository;
import com.socialmedia.presentation.dto.request.PostRequest;
import com.socialmedia.presentation.dto.response.PostIdResponse;
import com.socialmedia.presentation.dto.response.PostResponse;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class PostService {
    private final PostRepository posts;

    public PostService(PostRepository posts) {
        this.posts = posts;
    }

    public PostIdResponse create(AuthenticatedUser author, PostRequest request) {
        return new PostIdResponse(posts.create(author.userId(), request.content(), request.image()));
    }

    public List<PostResponse> findAll() {
        return posts.findAll().stream().map(PostResponse::from).toList();
    }

    public PostResponse findById(long id) {
        return PostResponse.from(requirePost(id));
    }

    public PostIdResponse update(long id, AuthenticatedUser author, PostRequest request) {
        if (!posts.update(id, author.userId(), request.content(), request.image())) {
            throw classifyWriteFailure(id, author.userId());
        }
        return new PostIdResponse(id);
    }

    public void delete(long id, AuthenticatedUser author) {
        if (!posts.delete(id, author.userId())) {
            throw classifyWriteFailure(id, author.userId());
        }
    }

    private Post requirePost(long id) {
        return posts.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    // The procedure enforces ownership atomically. Re-read only to classify a rejected write.
    private BusinessException classifyWriteFailure(long id, long userId) {
        Post current = requirePost(id);
        return new BusinessException(current.userId() == userId ? ErrorCode.CONFLICT : ErrorCode.FORBIDDEN);
    }
}

package com.hmall.gateway.filters;

import com.hmall.common.exception.UnauthorizedException;
import com.hmall.gateway.config.AuthProperties;
import com.hmall.gateway.utils.JwtTool;
import lombok.RequiredArgsConstructor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private final AuthProperties authProperties;
    private final JwtTool jwtTool;
    private final AntPathMatcher antPathMatcher=new AntPathMatcher();
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        //先获取用户的信息
        ServerHttpRequest request = exchange.getRequest();

        //判断是否需要做拦截
        if(isExcludePath(request.getPath().toString())){
            return chain.filter(exchange);
        }
        //获取token
        String token=null;
        List<String> headers = request.getHeaders().get("authorization");
        if(headers!=null&&!headers.isEmpty()){
            token = headers.get(0);
        }
        //校验并解析token
        Long userId=null;
        try {
            userId = jwtTool.parseToken(token);
        }catch (UnauthorizedException e){
            //进行登录拦截,设置http状态码
            ServerHttpResponse response = exchange.getResponse();
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return response.setComplete();
        }
        String userInfo=userId.toString();
        //传递用户信息
        ServerWebExchange swe = exchange.mutate()
                .request(builder -> builder.header("user-info", userInfo))
                .build();

        return chain.filter(swe);
    }

    @Override
    public int getOrder() {
        return 0;
    }

    private boolean isExcludePath(String path) {
        //若列表中不含
        List<String> excludePaths = authProperties.getExcludePaths();
//        List<String> collect = excludePaths.stream().filter(x ->antPathMatcher.match(x,path)).collect(Collectors.toList());
        return excludePaths.stream().anyMatch(x->antPathMatcher.match(x,path));

    }
}

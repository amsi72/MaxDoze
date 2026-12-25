package com.maxdoze.app;

interface IBypassShellService {
    void destroy() = 16777114;
    String exec(String command) = 1;
}

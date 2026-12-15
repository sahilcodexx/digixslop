package com.unscroll.app.service;

interface ISuspensionService {
    boolean setSuspended(String packageName, boolean suspended, int userId) = 0;
    void destroy() = 16777114;
}

package com.example.edgecachingfun;

import lombok.Value;

@Value
public class ProgressState {
    int percentComplete;
    boolean running;
    String lastUpdatedTimestamp;
    long secondsAgo;
}

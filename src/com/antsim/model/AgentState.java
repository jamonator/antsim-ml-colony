package com.antsim.model;

import java.io.Serializable;

/**
 * Represents the state of an individual agent (ant) in the simulation.
 * Implements immutable value object pattern for safe state management.
 */
public class AgentState implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final int x;
    private final int y;
    private final AgentType type;
    private final boolean carryingFood;
    private final long lastUpdateTime;
    private final long stopUntilTime;

    public enum AgentType implements Serializable {
        WORKER, QUEEN, NURSE, SOLDIER
    }

    private AgentState(Builder builder) {
        this.id = builder.id;
        this.x = builder.x;
        this.y = builder.y;
        this.type = builder.type;
        this.carryingFood = builder.carryingFood;
        this.lastUpdateTime = builder.lastUpdateTime;
        this.stopUntilTime = builder.stopUntilTime;
    }

    public int getId() {
        return id;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public AgentType getType() {
        return type;
    }

    public boolean isCarryingFood() {
        return carryingFood;
    }

    public long getLastUpdateTime() {
        return lastUpdateTime;
    }

    public long getStopUntilTime() {
        return stopUntilTime;
    }

    public boolean isStopped() {
        return System.currentTimeMillis() < stopUntilTime;
    }

    public Builder toBuilder() {
        return new Builder()
            .id(id)
            .x(x)
            .y(y)
            .type(type)
            .carryingFood(carryingFood)
            .lastUpdateTime(lastUpdateTime)
            .stopUntilTime(stopUntilTime);
    }

    public static class Builder {
        private int id;
        private int x;
        private int y;
        private AgentType type = AgentType.WORKER;
        private boolean carryingFood = false;
        private long lastUpdateTime = System.currentTimeMillis();
        private long stopUntilTime = 0;

        public Builder id(int id) {
            this.id = id;
            return this;
        }

        public Builder x(int x) {
            this.x = x;
            return this;
        }

        public Builder y(int y) {
            this.y = y;
            return this;
        }

        public Builder type(AgentType type) {
            this.type = type;
            return this;
        }

        public Builder carryingFood(boolean carrying) {
            this.carryingFood = carrying;
            return this;
        }

        public Builder lastUpdateTime(long time) {
            this.lastUpdateTime = time;
            return this;
        }

        public Builder stopUntilTime(long time) {
            this.stopUntilTime = time;
            return this;
        }

        public AgentState build() {
            return new AgentState(this);
        }
    }

    @Override
    public String toString() {
        return String.format("AgentState[id=%d, type=%s, pos=(%d,%d), carrying=%b]",
            id, type, x, y, carryingFood);
    }
}
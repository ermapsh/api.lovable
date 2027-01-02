# Distributed Transaction

1. Two-Phase Commit (2PC): all services commit, or all abort
    - Phase 1 (Prepare): coordinator asks "can you commit?"
      Each service does the work, locks the data, votes YES/NO
    - Phase 2 (Commit/Abort): all YES -> commit
      any NO or timeout -> abort
    + Strong atomicity
    - Blocking: if coordinator crashes after the votes,
      services wait while holding locks

2. Saga: a chain of local transactions, each commits immediately
    - On failure, run compensating transactions for completed steps
      (e.g. payment done -> refund)
      a. Choreography: no central controller, services react to events
        + loosely coupled   - hard to trace as steps grow
          b. Orchestrator: a central service tells each one what to do
        + easy to track     - extra component, can hold too much logic
    + No long-held locks, scales well
    - Eventual consistency: others can see intermediate data
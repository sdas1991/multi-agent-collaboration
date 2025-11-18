"""State management for multi-agent workflows."""
import logging
from typing import Any, Dict, List, Optional
from datetime import datetime
from pydantic import BaseModel

logger = logging.getLogger(__name__)


class StateVersion(BaseModel):
    """Represents a version of the state."""
    version: int
    timestamp: datetime
    data: Dict[str, Any]
    changed_by: Optional[str] = None


class StateManager:
    """Manages shared state across agents with versioning."""

    def __init__(self):
        self.current_state: Dict[str, Any] = {}
        self.history: List[StateVersion] = []
        self.version = 0

    def get(self, key: str, default: Any = None) -> Any:
        """Get a value from the state."""
        return self.current_state.get(key, default)

    def get_all(self) -> Dict[str, Any]:
        """Get the entire current state."""
        return self.current_state.copy()

    def set(self, key: str, value: Any, changed_by: Optional[str] = None) -> int:
        """Set a value in the state and create a new version."""
        # Create a snapshot of the current state
        self._create_snapshot(changed_by)

        # Update the state
        self.current_state[key] = value
        self.version += 1

        logger.info(f"State updated: {key} = {value} (v{self.version})")

        return self.version

    def update(self, updates: Dict[str, Any], changed_by: Optional[str] = None) -> int:
        """Update multiple values in the state."""
        # Create a snapshot of the current state
        self._create_snapshot(changed_by)

        # Update the state
        self.current_state.update(updates)
        self.version += 1

        logger.info(f"State updated with {len(updates)} changes (v{self.version})")

        return self.version

    def delete(self, key: str, changed_by: Optional[str] = None) -> bool:
        """Delete a value from the state."""
        if key not in self.current_state:
            return False

        # Create a snapshot of the current state
        self._create_snapshot(changed_by)

        del self.current_state[key]
        self.version += 1

        logger.info(f"State key deleted: {key} (v{self.version})")

        return True

    def _create_snapshot(self, changed_by: Optional[str] = None):
        """Create a snapshot of the current state."""
        snapshot = StateVersion(
            version=self.version,
            timestamp=datetime.now(),
            data=self.current_state.copy(),
            changed_by=changed_by
        )
        self.history.append(snapshot)

    def get_version(self, version: int) -> Optional[StateVersion]:
        """Get a specific version of the state."""
        for snapshot in self.history:
            if snapshot.version == version:
                return snapshot
        return None

    def get_history(self, limit: int = 10) -> List[StateVersion]:
        """Get recent state history."""
        return self.history[-limit:]

    def rollback(self, version: int) -> bool:
        """Rollback to a specific version."""
        snapshot = self.get_version(version)
        if not snapshot:
            return False

        self.current_state = snapshot.data.copy()
        self.version += 1

        logger.info(f"State rolled back to version {version} (new version: {self.version})")

        return True

    def clear(self):
        """Clear the entire state."""
        self._create_snapshot("system")
        self.current_state = {}
        self.version += 1

        logger.info("State cleared")

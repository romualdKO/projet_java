# Diagrammes UML (Mermaid)

## Architecture des modules
```mermaid
flowchart LR
    client[client<br/>JavaFX 3D, HUD, prédiction] -->|TCP, protocole binaire| server[server<br/>lobby, boucle 60 Hz]
    client --> common
    server --> common[common<br/>modèles, physique, World, IA, protocole]
```

## Classes principales (simulation partagée)
```mermaid
classDiagram
    class World {
        +addShip(id) Ship
        +step(inputs, dt)
        +eliminate(id)
        +isGameOver() boolean
        +setPvp(boolean)
    }
    class Ship
    class Asteroid
    class Bullet
    class InputState
    class PhysicsEngine { +stepShip(ship, input, dt) }
    class CollisionDetector
    class EntityFactory
    class GameListener {
        <<interface>>
        +onShot()
        +onAsteroidExploded()
        +onShipDestroyed()
        +onShipRespawned()
        +onTeleport()
    }
    class BotController { +decide(world, ship, dt) InputState }
    World o-- Ship
    World o-- Asteroid
    World o-- Bullet
    World ..> PhysicsEngine
    World ..> CollisionDetector
    World ..> EntityFactory
    World --> GameListener : notifie
    BotController ..> World
```

## Patron State côté serveur
```mermaid
stateDiagram-v2
    [*] --> LobbyState
    LobbyState --> PlayingState : tous prêts (compte à rebours)
    PlayingState --> LobbyState : partie terminée
    PlayingState --> PlayingState : déconnexion (30 s pour revenir)
```

## Côté client : GameView et Observer
```mermaid
classDiagram
    class GameView { <<interface>> +state() RenderState +isGameOver() +statusLine() }
    class SoloGame
    class NetGame
    class AttractGame
    class Effects
    class Sound
    class GameRenderer
    GameView <|.. SoloGame
    GameView <|.. NetGame
    GameView <|.. AttractGame
    GameListener <|.. Effects
    Effects ..> Sound
    SoloGame --> GameListener
    NetGame --> GameListener
    GameRenderer --> GameView : dessine
    GameRenderer --> Effects
```

## Séquence : une partie en réseau
```mermaid
sequenceDiagram
    participant C as Client
    participant S as Serveur
    C->>S: Hello(pseudo, couleur)
    S-->>C: Welcome(id, jeton)
    C->>S: SetReady(true)
    S-->>C: LobbyState / compte à rebours
    S-->>C: GameStart
    loop 60 Hz côté client
        C->>S: Input(seq, touches)
    end
    loop 30 Hz
        S-->>C: Snapshot(ack seq, entités)
    end
    S-->>C: Event(tir, explosion, téléportation…)
    S-->>C: GameOver(classement)
```

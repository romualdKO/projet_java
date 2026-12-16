package com.esatic.neondrift.common.factory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.esatic.neondrift.common.GameConstants;
import com.esatic.neondrift.common.model.Asteroid;
import com.esatic.neondrift.common.model.Bullet;
import com.esatic.neondrift.common.model.Ship;
import com.esatic.neondrift.common.physics.CollisionDetector;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class EntityFactoryTest {

    private final EntityFactory factory = new EntityFactory(new Random(5));

    @Test
    void shapesAreIrregularPolygonsWithinBounds() {
        for (int size = 1; size <= 3; size++) {
            double[] shape = AsteroidShapeGenerator.generate(new Random(size), size);
            assertEquals(AsteroidShapeGenerator.vertexCount(size), shape.length);
            double min = Double.MAX_VALUE;
            double max = 0;
            for (double f : shape) {
                assertTrue(f >= AsteroidShapeGenerator.MIN_FACTOR && f <= AsteroidShapeGenerator.MAX_FACTOR);
                min = Math.min(min, f);
                max = Math.max(max, f);
            }
            assertTrue(max - min > 0.05, "contour irrégulier");
        }
    }

    @Test
    void fragmentCountsAndSizes() {
        Asteroid big = factory.asteroid(3, 100, 100, 0, 0);
        List<Asteroid> f3 = factory.fragments(big);
        assertTrue(f3.size() >= 2 && f3.size() <= 3);
        assertTrue(f3.stream().allMatch(a -> a.size() == 2));

        Asteroid medium = factory.asteroid(2, 100, 100, 0, 0);
        assertEquals(2, factory.fragments(medium).size());

        Asteroid small = factory.asteroid(1, 100, 100, 0, 0);
        assertTrue(factory.fragments(small).isEmpty());
    }

    @Test
    void idsAreUnique() {
        int a = factory.asteroid(1, 0, 0, 0, 0).id();
        int b = factory.asteroid(1, 0, 0, 0, 0).id();
        assertTrue(a != b);
    }

    @Test
    void bulletStartsAtShipNoseWithShipVelocity() {
        Ship s = new Ship(3, 400, 400, 0);
        s.vy = 50;
        Bullet b = factory.bullet(s);
        assertEquals(400 + GameConstants.SHIP_NOSE, b.x, 1e-9);
        assertEquals(GameConstants.BULLET_SPEED, b.vx, 1e-9);
        assertEquals(50, b.vy, 1e-9);
        assertEquals(3, b.ownerId());
    }

    @Test
    void collisionDetectionWorksAcrossWorldEdges() {
        assertTrue(CollisionDetector.circlesOverlap(2, 500, 5, GameConstants.WORLD_WIDTH - 3, 500, 5));
        assertTrue(CollisionDetector.circlesOverlap(500, 1, 5, 500, GameConstants.WORLD_HEIGHT - 2, 5));
        assertTrue(!CollisionDetector.circlesOverlap(100, 100, 5, 300, 100, 5));
        assertEquals(10, CollisionDetector.torusDistance(5, 5, GameConstants.WORLD_WIDTH - 5, 5), 1e-9);
    }
}

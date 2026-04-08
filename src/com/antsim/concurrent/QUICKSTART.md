#!/bin/bash
# Quick Start Script for Virtual Thread Integration
# This script helps you get started with virtual threads in AntSim

echo "================================"
echo "AntSim Virtual Thread Integration"
echo "Quick Start Guide"
echo "================================"
echo ""

# Check Java version
echo "[1] Checking Java version..."
java_version=$(java -version 2>&1 | head -n 1 | cut -d'"' -f2)
echo "Current Java version: $java_version"

# Extract major version number
major_version=$(echo $java_version | cut -d'.' -f1)
if [ "$major_version" -lt 21 ]; then
    echo "❌ ERROR: Java 21+ required for virtual threads"
    echo "Current version: $java_version"
    echo "Please install Java 21 or higher"
    exit 1
else
    echo "✓ Java version compatible: $java_version"
fi
echo ""

# Navigate to project directory
cd /home/bear/Desktop/project/AntSim-main

# Create output directory
echo "[2] Creating output directory..."
mkdir -p build/concurrent
echo "✓ Output directory created"
echo ""

# Compile the concurrent package
echo "[3] Compiling concurrent package..."
javac --release 21 \
    -d build/concurrent \
    -cp . \
    src/com/antsim/concurrent/*.java

if [ $? -eq 0 ]; then
    echo "✓ Compilation successful"
else
    echo "❌ Compilation failed"
    exit 1
fi
echo ""

# Run the demo
echo "[4] Running virtual thread demo..."
echo "-----------------------------------"
java --enable-preview \
     -cp build/concurrent \
     com.antsim.concurrent.VirtualThreadDemo

echo ""
echo "================================"
echo "Quick Start Complete!"
echo "================================"
echo ""
echo "Next Steps:"
echo "1. Review the demo output above"
echo "2. Integrate VirtualThreadGamePanel into your project"
echo "3. Experiment with different batch sizes and concurrency limits"
echo "4. Monitor performance improvements in your simulation"
echo ""
echo "For detailed implementation guide, see: src/com/antsim/concurrent/README.md"
echo ""